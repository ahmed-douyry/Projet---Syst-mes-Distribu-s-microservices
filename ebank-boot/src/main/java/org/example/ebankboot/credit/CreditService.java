package org.example.ebankboot.credit;

import org.example.ebankboot.notification.NotificationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

@Service
public class CreditService {
    private final JdbcTemplate jdbc;
    private final CreditPolicy policy;
    private final NotificationService notifications;
    private final CreditKafkaOutbox events;
    private final RestClient remote = remoteClient();
    @Value("${ebank.credit-service.url:}") private String remoteUrl;
    @Value("${ebank.internal-events-token:}") private String internalToken;
    @Autowired
    public CreditService(JdbcTemplate jdbc, CreditPolicy policy, NotificationService notifications, CreditKafkaOutbox events) {
        this.jdbc = jdbc; this.policy = policy; this.notifications = notifications; this.events = events;
    }
    public CreditService(JdbcTemplate jdbc, CreditPolicy policy, NotificationService notifications) {
        this(jdbc, policy, notifications, null);
    }

    @Transactional
    public Application create(String subject, BigDecimal amount, int months, String channel) {
        policy.validate(amount, months);
        if (remoteEnabled()) return remotePost("", Map.of("subject", subject, "amount", amount, "durationMonths", months));
        String reference = "CR-" + UUID.randomUUID();
        jdbc.update("INSERT INTO credit_application(reference,subject,amount,duration_months,status,channel,created_at) VALUES(?,?,?,?,?,?,?)",
                reference, subject, amount, months, "PENDING", channel, OffsetDateTime.now(ZoneOffset.UTC));
        if (events != null && events.enabled()) events.enqueue(reference, subject, "CREATED", "PENDING", channel);
        return byReference(reference);
    }

    @Transactional
    public Application createTelegram(String subject, BigDecimal amount, int months, long updateId) {
        policy.validate(amount, months);
        if (remoteEnabled()) {
            List<Application> legacy = jdbc.query("SELECT reference,subject,amount,duration_months,status,channel,created_at,decided_at,decision_reason FROM credit_application WHERE telegram_update_id=?", this::map, updateId);
            if (!legacy.isEmpty()) return legacy.getFirst();
            return remotePost("/telegram", Map.of("subject", subject, "amount", amount, "durationMonths", months, "updateId", updateId));
        }
        String reference = "CR-" + UUID.randomUUID();
        try {
            jdbc.update("INSERT INTO credit_application(reference,subject,amount,duration_months,status,channel,created_at,telegram_update_id) VALUES(?,?,?,?,?,?,?,?)",
                    reference, subject, amount, months, "PENDING", "TELEGRAM", OffsetDateTime.now(ZoneOffset.UTC), updateId);
        } catch (org.springframework.dao.DuplicateKeyException duplicate) {
            return jdbc.query("SELECT reference,subject,amount,duration_months,status,channel,created_at,decided_at,decision_reason FROM credit_application WHERE telegram_update_id=?",
                    this::map, updateId).getFirst();
        }
        if (events != null && events.enabled()) events.enqueue(reference, subject, "CREATED", "PENDING", "TELEGRAM");
        return byReference(reference);
    }

    public List<Application> mine(String subject) {
        List<Application> legacy = jdbc.query("SELECT reference,subject,amount,duration_months,status,channel,created_at,decided_at,decision_reason FROM credit_application WHERE subject=? ORDER BY created_at DESC", this::map, subject);
        if (!remoteEnabled()) return legacy;
        return Stream.concat(legacy.stream(), Stream.of(remoteGet("/mine?subject=" + encode(subject), Application[].class)))
                .sorted((left, right) -> right.createdAt().compareTo(left.createdAt())).toList();
    }

    public Application mineByReference(String subject, String reference) {
        if (remoteEnabled()) {
            List<Application> legacy = jdbc.query("SELECT reference,subject,amount,duration_months,status,channel,created_at,decided_at,decision_reason FROM credit_application WHERE subject=? AND reference=?", this::map, subject, reference);
            if (!legacy.isEmpty()) return legacy.getFirst();
            return remoteGet("/mine/" + encode(reference) + "?subject=" + encode(subject), Application.class);
        }
        Application application = byReference(reference);
        if (!application.clientId().equals(subject)) throw new IllegalArgumentException("Demande introuvable.");
        return application;
    }

    public List<Application> all(Instant from, Instant to) {
        List<Application> legacy = jdbc.query("SELECT reference,subject,amount,duration_months,status,channel,created_at,decided_at,decision_reason FROM credit_application ORDER BY created_at DESC", this::map).stream()
                .filter(item -> (from == null || !item.createdAt().isBefore(from)) && (to == null || !item.createdAt().isAfter(to))).toList();
        if (!remoteEnabled()) return legacy;
        String parameters = "?" + (from == null ? "" : "from=" + encode(from.toString()))
                + (from != null && to != null ? "&" : "") + (to == null ? "" : "to=" + encode(to.toString()));
        return Stream.concat(legacy.stream(), Stream.of(remoteGet(parameters, Application[].class)))
                .sorted((left, right) -> right.createdAt().compareTo(left.createdAt())).toList();
    }

    @Transactional
    public Application decide(String reference, String decision, String reason) {
        if (!"ACCEPTED".equals(decision) && !"REJECTED".equals(decision))
            throw new IllegalArgumentException("Décision invalide.");
        if (reason == null || reason.strip().length() < 3 || reason.length() > 1000)
            throw new IllegalArgumentException("Un motif de décision de 3 à 1000 caractères est obligatoire.");
        if (remoteEnabled()) {
            List<Application> legacy = jdbc.query("SELECT reference,subject,amount,duration_months,status,channel,created_at,decided_at,decision_reason FROM credit_application WHERE reference=?", this::map, reference);
            if (legacy.isEmpty()) return remotePost("/" + encode(reference) + "/decision", Map.of("decision", decision, "reason", reason.strip()));
        }
        Application current = byReference(reference);
        if (!"PENDING".equals(current.status())) {
            if (current.status().equals(decision)) return current;
            throw new IllegalStateException("Cette demande a déjà reçu une décision.");
        }
        int updated = jdbc.update("UPDATE credit_application SET status=?,decided_at=?,decision_reason=? WHERE reference=? AND status='PENDING'",
                decision, OffsetDateTime.now(ZoneOffset.UTC), reason.strip(), reference);
        if (updated == 0) throw new IllegalStateException("Cette demande a déjà reçu une décision.");
        if (events != null && events.enabled()) events.enqueue(reference, current.clientId(), "DECIDED", decision, current.channel());
        else notifications.decision(current.clientId(), reference, decision);
        return byReference(reference);
    }

    private Application byReference(String reference) {
        return jdbc.query("SELECT reference,subject,amount,duration_months,status,channel,created_at,decided_at,decision_reason FROM credit_application WHERE reference=?",
                this::map, reference).stream().findFirst().orElseThrow(() -> new IllegalArgumentException("Demande introuvable."));
    }

    private Application map(java.sql.ResultSet rs, int row) throws java.sql.SQLException {
        OffsetDateTime decided = rs.getObject(8, OffsetDateTime.class);
        return new Application(rs.getString(1), rs.getString(2), rs.getBigDecimal(3), rs.getInt(4), rs.getString(5), rs.getString(6),
                rs.getObject(7, OffsetDateTime.class).toInstant(), decided == null ? null : decided.toInstant(), rs.getString(9));
    }

    private boolean remoteEnabled() { return remoteUrl != null && !remoteUrl.isBlank(); }
    private String remoteBase() { return remoteUrl.replaceAll("/+$", "") + "/api/internal/credit-applications"; }
    private static String encode(String value) { return URLEncoder.encode(value, StandardCharsets.UTF_8); }
    private static RestClient remoteClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(10000);
        return RestClient.builder().requestFactory(factory).build();
    }
    private Application remotePost(String path, Object body) {
        try {
            return remote.post().uri(remoteBase() + path).header("X-Ebank-Event-Token", internalToken).body(body)
                    .retrieve().body(Application.class);
        } catch (RestClientResponseException error) { throw remoteError(error); }
        catch (ResourceAccessException error) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service de crédit temporairement indisponible."); }
    }
    private <T> T remoteGet(String path, Class<T> type) {
        try {
            return remote.get().uri(remoteBase() + path).header("X-Ebank-Event-Token", internalToken)
                    .retrieve().body(type);
        } catch (RestClientResponseException error) { throw remoteError(error); }
        catch (ResourceAccessException error) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service de crédit temporairement indisponible."); }
    }
    private RuntimeException remoteError(RestClientResponseException error) {
        int status = error.getStatusCode().value();
        if (status == 400 || status == 404) return new IllegalArgumentException("Demande de crédit introuvable ou invalide.");
        if (status == 409) return new IllegalStateException("Cette demande a déjà reçu une décision.");
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service de crédit temporairement indisponible.");
    }

    public record Application(String reference, String clientId, BigDecimal amount, int durationMonths, String status,
                              String channel, Instant createdAt, Instant decidedAt, String decisionReason) { }
}
