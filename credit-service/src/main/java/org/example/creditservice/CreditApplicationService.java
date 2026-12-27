package org.example.creditservice;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CreditApplicationService {
    private static final String COLUMNS = "reference,subject,amount,duration_months,status,channel,created_at,decided_at,decision_reason";
    private final JdbcTemplate jdbc;
    private final CreditPolicy policy;
    private final CreditKafkaOutbox events;
    private final TransactionTemplate transactions;

    public CreditApplicationService(JdbcTemplate jdbc, CreditPolicy policy, CreditKafkaOutbox events, TransactionTemplate transactions) {
        this.jdbc = jdbc; this.policy = policy; this.events = events; this.transactions = transactions;
    }

    @Transactional
    public CreditApplication create(String subject, BigDecimal amount, int months) {
        requireSubject(subject);
        policy.validate(amount, months);
        String reference = reference();
        jdbc.update("INSERT INTO credit_application(reference,subject,amount,duration_months,status,channel,created_at) VALUES(?,?,?,?,?,?,?)",
                reference, subject, amount, months, "PENDING", "ANGULAR", now());
        events.enqueue(reference, subject, "CREATED", "PENDING", "ANGULAR");
        return byReference(reference);
    }

    public CreditApplication createTelegram(String subject, BigDecimal amount, int months, long updateId) {
        requireSubject(subject);
        policy.validate(amount, months);
        if (updateId <= 0) throw new IllegalArgumentException("Mise à jour Telegram invalide.");
        try {
            return transactions.execute(status -> {
                String reference = reference();
                jdbc.update("INSERT INTO credit_application(reference,subject,amount,duration_months,status,channel,created_at,telegram_update_id) VALUES(?,?,?,?,?,?,?,?)",
                        reference, subject, amount, months, "PENDING", "TELEGRAM", now(), updateId);
                events.enqueue(reference, subject, "CREATED", "PENDING", "TELEGRAM");
                return byReference(reference);
            });
        } catch (DuplicateKeyException duplicate) {
            return jdbc.query("SELECT " + COLUMNS + " FROM credit_application WHERE telegram_update_id=?", this::map, updateId)
                    .stream().findFirst().orElseThrow(() -> duplicate);
        }
    }

    public List<CreditApplication> mine(String subject) {
        requireSubject(subject);
        return jdbc.query("SELECT " + COLUMNS + " FROM credit_application WHERE subject=? ORDER BY created_at DESC", this::map, subject);
    }

    public CreditApplication mineByReference(String subject, String reference) {
        requireSubject(subject);
        return jdbc.query("SELECT " + COLUMNS + " FROM credit_application WHERE subject=? AND reference=?", this::map, subject, reference)
                .stream().findFirst().orElseThrow(() -> new IllegalArgumentException("Demande introuvable."));
    }

    public List<CreditApplication> all(Instant from, Instant to) {
        return jdbc.query("SELECT " + COLUMNS + " FROM credit_application ORDER BY created_at DESC", this::map).stream()
                .filter(item -> (from == null || !item.createdAt().isBefore(from)) && (to == null || !item.createdAt().isAfter(to)))
                .toList();
    }

    @Transactional
    public CreditApplication decide(String reference, String decision, String reason) {
        if (!"ACCEPTED".equals(decision) && !"REJECTED".equals(decision)) throw new IllegalArgumentException("Décision invalide.");
        if (reason == null || reason.strip().length() < 3 || reason.length() > 1000)
            throw new IllegalArgumentException("Un motif de décision de 3 à 1000 caractères est obligatoire.");
        CreditApplication current = byReference(reference);
        if (!"PENDING".equals(current.status())) {
            if (current.status().equals(decision)) return current;
            throw new IllegalStateException("Cette demande a déjà reçu une décision.");
        }
        int updated = jdbc.update("UPDATE credit_application SET status=?,decided_at=?,decision_reason=? WHERE reference=? AND status='PENDING'",
                decision, now(), reason.strip(), reference);
        if (updated == 0) throw new IllegalStateException("Cette demande a déjà reçu une décision.");
        events.enqueue(reference, current.clientId(), "DECIDED", decision, current.channel());
        return byReference(reference);
    }

    private CreditApplication byReference(String reference) {
        return jdbc.query("SELECT " + COLUMNS + " FROM credit_application WHERE reference=?", this::map, reference)
                .stream().findFirst().orElseThrow(() -> new IllegalArgumentException("Demande introuvable."));
    }

    private CreditApplication map(ResultSet rs, int row) throws SQLException {
        OffsetDateTime decided = rs.getObject(8, OffsetDateTime.class);
        return new CreditApplication(rs.getString(1), rs.getString(2), rs.getBigDecimal(3), rs.getInt(4), rs.getString(5),
                rs.getString(6), rs.getObject(7, OffsetDateTime.class).toInstant(), decided == null ? null : decided.toInstant(), rs.getString(9));
    }

    private static void requireSubject(String subject) {
        if (subject == null || subject.isBlank() || subject.length() > 160) throw new IllegalArgumentException("Identité client invalide.");
    }
    private static String reference() { return "CR-" + UUID.randomUUID(); }
    private static OffsetDateTime now() { return OffsetDateTime.now(ZoneOffset.UTC); }
}
