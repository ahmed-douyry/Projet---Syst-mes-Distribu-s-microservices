package org.example.ebankboot.telegram;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TelegramLinkService {
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private final SecureRandom random = new SecureRandom();
    private final Map<String, PendingLink> pending = new ConcurrentHashMap<>();
    private final JdbcTemplate jdbc;

    public TelegramLinkService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public PairingCode createPairingCode(String subject) {
        pending.entrySet().removeIf(e -> e.getValue().expiresAt().isBefore(Instant.now()));
        String code;
        Instant expiry = Instant.now().plus(CODE_LIFETIME);
        do { code = "%08d".formatted(random.nextInt(100_000_000)); }
        while (pending.putIfAbsent(code, new PendingLink(subject, expiry)) != null);
        return new PairingCode(code, expiry);
    }

    public LinkStatus status(String subject) {
        return findBySubject(subject).map(link -> new LinkStatus(true, link.username(), link.firstName(), link.lastName(), link.linkedAt()))
                .orElse(new LinkStatus(false, null, null, null, null));
    }

    public Optional<Link> findBySubject(String subject) {
        return jdbc.query("SELECT subject, telegram_id, username, first_name, last_name, linked_at FROM telegram_link WHERE subject=?",
                (rs, row) -> new Link(rs.getString(1), rs.getLong(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getObject(6, java.time.OffsetDateTime.class).toInstant()), subject).stream().findFirst();
    }

    public Optional<Link> findByTelegramId(long id) {
        return jdbc.query("SELECT subject, telegram_id, username, first_name, last_name, linked_at FROM telegram_link WHERE telegram_id=?",
                (rs, row) -> new Link(rs.getString(1), rs.getLong(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getObject(6, java.time.OffsetDateTime.class).toInstant()), id).stream().findFirst();
    }

    public synchronized LinkResult link(String code, Long telegramId, String username, String firstName, String lastName) {
        PendingLink request = pending.get(code);
        if (request == null || !request.expiresAt().isAfter(Instant.now())) {
            pending.remove(code);
            return new LinkResult(false, "Code invalide ou expiré. Générez un nouveau code dans eBank.");
        }
        if (findByTelegramId(telegramId).filter(link -> !link.subject().equals(request.subject())).isPresent())
            return new LinkResult(false, "Ce compte Telegram est déjà relié à un autre compte eBank.");
        jdbc.update("DELETE FROM telegram_link WHERE subject=?", request.subject());
        jdbc.update("INSERT INTO telegram_link(subject,telegram_id,username,first_name,last_name,linked_at) VALUES(?,?,?,?,?,?)",
                request.subject(), telegramId, username, firstName, lastName, java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC));
        jdbc.update("DELETE FROM telegram_alert_preference WHERE subject=?", request.subject());
        pending.remove(code);
        return new LinkResult(true, "Votre compte Telegram est maintenant relié à eBank.");
    }

    public LinkResult link(String code, Long telegramId, String username) { return link(code, telegramId, username, null, null); }

    public void unlink(String subject) {
        jdbc.update("DELETE FROM telegram_link WHERE subject=?", subject);
        jdbc.update("DELETE FROM telegram_alert_preference WHERE subject=?", subject);
        pending.entrySet().removeIf(e -> e.getValue().subject().equals(subject));
    }

    public record PairingCode(String code, Instant expiresAt) { }
    public record LinkStatus(boolean linked, String username, String firstName, String lastName, Instant linkedAt) { }
    public record LinkResult(boolean linked, String message) { }
    public record Link(String subject, long telegramId, String username, String firstName, String lastName, Instant linkedAt) { }
    private record PendingLink(String subject, Instant expiresAt) { }
}
