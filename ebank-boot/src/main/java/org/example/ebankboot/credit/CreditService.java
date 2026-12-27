package org.example.ebankboot.credit;

import org.example.ebankboot.notification.NotificationService;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Autowired;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
public class CreditService {
    private final JdbcTemplate jdbc;
    private final CreditPolicy policy;
    private final NotificationService notifications;
    private final CreditKafkaOutbox events;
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
        String reference = "CR-" + UUID.randomUUID();
        jdbc.update("INSERT INTO credit_application(reference,subject,amount,duration_months,status,channel,created_at) VALUES(?,?,?,?,?,?,?)",
                reference, subject, amount, months, "PENDING", channel, OffsetDateTime.now(ZoneOffset.UTC));
        if (events != null && events.enabled()) events.enqueue(reference, subject, "CREATED", "PENDING", channel);
        return byReference(reference);
    }

    @Transactional
    public Application createTelegram(String subject, BigDecimal amount, int months, long updateId) {
        policy.validate(amount, months);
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
        return jdbc.query("SELECT reference,subject,amount,duration_months,status,channel,created_at,decided_at,decision_reason FROM credit_application WHERE subject=? ORDER BY created_at DESC", this::map, subject);
    }

    public Application mineByReference(String subject, String reference) {
        Application application = byReference(reference);
        if (!application.clientId().equals(subject)) throw new IllegalArgumentException("Demande introuvable.");
        return application;
    }

    public List<Application> all(Instant from, Instant to) {
        return jdbc.query("SELECT reference,subject,amount,duration_months,status,channel,created_at,decided_at,decision_reason FROM credit_application ORDER BY created_at DESC", this::map).stream()
                .filter(item -> (from == null || !item.createdAt().isBefore(from)) && (to == null || !item.createdAt().isAfter(to))).toList();
    }

    @Transactional
    public Application decide(String reference, String decision, String reason) {
        if (!"ACCEPTED".equals(decision) && !"REJECTED".equals(decision))
            throw new IllegalArgumentException("Décision invalide.");
        Application current = byReference(reference);
        if (!"PENDING".equals(current.status())) {
            if (current.status().equals(decision)) return current;
            throw new IllegalStateException("Cette demande a déjà reçu une décision.");
        }
        int updated = jdbc.update("UPDATE credit_application SET status=?,decided_at=?,decision_reason=? WHERE reference=? AND status='PENDING'",
                decision, OffsetDateTime.now(ZoneOffset.UTC), reason, reference);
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

    public record Application(String reference, String clientId, BigDecimal amount, int durationMonths, String status,
                              String channel, Instant createdAt, Instant decidedAt, String decisionReason) { }
}
