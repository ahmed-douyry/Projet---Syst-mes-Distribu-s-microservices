package org.example.ebankboot.notification;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class NotificationService {
    private final JdbcTemplate jdbc;
    private final org.example.ebankboot.telegram.TelegramAlertService alerts;
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>> listeners = new ConcurrentHashMap<>();
    public NotificationService(JdbcTemplate jdbc, org.example.ebankboot.telegram.TelegramAlertService alerts) { this.jdbc = jdbc; this.alerts = alerts; }

    public void decision(String subject, String reference, String decision) {
        String message = "Votre demande " + reference + " a été " + ("ACCEPTED".equals(decision) ? "acceptée." : "refusée.");
        UUID id = UUID.randomUUID();
        try {
            jdbc.update("INSERT INTO bank_notification(id,subject,reference,decision,message,created_at) VALUES(?,?,?,?,?,?)",
                    id, subject, reference, decision, message, OffsetDateTime.now(ZoneOffset.UTC));
        } catch (org.springframework.dao.DuplicateKeyException ignored) { return; }
        Runnable send = () -> { publish(subject); alerts.decision(subject, reference, decision); };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { send.run(); }
            });
        } else send.run();
    }

    public List<Notification> mine(String subject) {
        return jdbc.query("SELECT id,reference,decision,message,created_at,read_at FROM bank_notification WHERE subject=? ORDER BY created_at DESC,id DESC LIMIT 200",
                (rs, row) -> new Notification(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getString(4),
                        rs.getObject(5, OffsetDateTime.class).toInstant(), rs.getObject(6, OffsetDateTime.class) == null ? null : rs.getObject(6, OffsetDateTime.class).toInstant()), subject);
    }

    public long unreadCount(String subject) {
        Long count = jdbc.queryForObject("SELECT COUNT(*) FROM bank_notification WHERE subject=? AND read_at IS NULL", Long.class, subject);
        return count == null ? 0 : count;
    }

    public void markRead(String subject, UUID id) {
        int updated = jdbc.update("UPDATE bank_notification SET read_at=? WHERE subject=? AND id=? AND read_at IS NULL",
                OffsetDateTime.now(ZoneOffset.UTC), subject, id);
        if (updated == 0 && jdbc.queryForObject("SELECT COUNT(*) FROM bank_notification WHERE subject=? AND id=?", Long.class, subject, id) == 0)
            throw new IllegalArgumentException("Notification introuvable.");
        if (updated > 0) publish(subject);
    }

    public void markAllRead(String subject) {
        jdbc.update("UPDATE bank_notification SET read_at=? WHERE subject=? AND read_at IS NULL", OffsetDateTime.now(ZoneOffset.UTC), subject);
        publish(subject);
    }

    public SseEmitter stream(String subject) {
        SseEmitter emitter = new SseEmitter(0L);
        listeners.computeIfAbsent(subject, ignored -> new CopyOnWriteArrayList<>()).add(emitter);
        emitter.onCompletion(() -> listeners.getOrDefault(subject, new CopyOnWriteArrayList<>()).remove(emitter));
        emitter.onError(error -> listeners.getOrDefault(subject, new CopyOnWriteArrayList<>()).remove(emitter));
        return emitter;
    }

    private void publish(String subject) {
        listeners.getOrDefault(subject, new CopyOnWriteArrayList<>()).removeIf(emitter -> {
            try { emitter.send(SseEmitter.event().name("refresh").data("{}")); return false; }
            catch (Exception exception) { emitter.complete(); return true; }
        });
    }

    public record Notification(UUID id, String reference, String decision, String message, Instant createdAt, Instant readAt) { }
}
