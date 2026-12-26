package org.example.ebankboot.telegram;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

@Service
public class TelegramLinkService {
    private static final Duration CODE_LIFETIME = Duration.ofMinutes(10);
    private final SecureRandom random = new SecureRandom();
    private final JdbcTemplate jdbc;

    public TelegramLinkService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public PairingCode createPairingCode(String subject) {
        return createPairingCode(subject, null);
    }

    public PairingCode createPairingCode(String subject, String verifiedEmail) {
        jdbc.update("DELETE FROM telegram_pairing_code WHERE expires_at < ?", java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC));
        jdbc.update("DELETE FROM telegram_pairing_code WHERE subject = ?", subject);
        Instant expiry = Instant.now().plus(CODE_LIFETIME);
        for (int attempt = 0; attempt < 10; attempt++) {
            String code = "%08d".formatted(random.nextInt(100_000_000));
            try {
                jdbc.update("INSERT INTO telegram_pairing_code(code,subject,expires_at,verified_email) VALUES(?,?,?,?)",
                        code, subject, java.time.OffsetDateTime.ofInstant(expiry, java.time.ZoneOffset.UTC), verifiedEmail);
                return new PairingCode(code, expiry);
            } catch (org.springframework.dao.DuplicateKeyException collision) {
                // A new random code is generated without replacing another client's active code.
            }
        }
        throw new IllegalStateException("Impossible de générer un code de liaison unique.");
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

    @Transactional
    public synchronized LinkResult link(String code, Long telegramId, String username, String firstName, String lastName) {
        PendingLink request = jdbc.query("SELECT subject, expires_at, verified_email FROM telegram_pairing_code WHERE code=? FOR UPDATE",
                (rs, row) -> new PendingLink(rs.getString(1), rs.getObject(2, java.time.OffsetDateTime.class).toInstant(), rs.getString(3)), code)
                .stream().findFirst().orElse(null);
        if (request == null || !request.expiresAt().isAfter(Instant.now())) {
            jdbc.update("DELETE FROM telegram_pairing_code WHERE code=?", code);
            return new LinkResult(false, "Code invalide ou expiré. Générez un nouveau code dans eBank.");
        }
        if (findByTelegramId(telegramId).filter(link -> !link.subject().equals(request.subject())).isPresent())
            return new LinkResult(false, "Ce compte Telegram est déjà relié à un autre compte eBank.");
        jdbc.update("DELETE FROM telegram_link WHERE subject=?", request.subject());
        jdbc.update("INSERT INTO telegram_link(subject,telegram_id,username,first_name,last_name,linked_at,verified_email) VALUES(?,?,?,?,?,?,?)",
                request.subject(), telegramId, username, firstName, lastName, java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC), request.verifiedEmail());
        jdbc.update("DELETE FROM telegram_alert_preference WHERE subject=?", request.subject());
        jdbc.update("DELETE FROM telegram_pairing_code WHERE subject=?", request.subject());
        return new LinkResult(true, "Votre compte Telegram est maintenant relié à eBank.");
    }

    public LinkResult link(String code, Long telegramId, String username) { return link(code, telegramId, username, null, null); }

    public void unlink(String subject) {
        jdbc.update("DELETE FROM telegram_link WHERE subject=?", subject);
        jdbc.update("DELETE FROM telegram_alert_preference WHERE subject=?", subject);
        jdbc.update("DELETE FROM telegram_pairing_code WHERE subject=?", subject);
    }

    public void updateVerifiedEmail(String subject, String email) {
        jdbc.update("UPDATE telegram_link SET verified_email=? WHERE subject=?", email, subject);
    }

    public String verifiedEmail(Link link) {
        return jdbc.query("SELECT verified_email FROM telegram_link WHERE subject=? AND telegram_id=?",
                rs -> rs.next() ? rs.getString(1) : null, link.subject(), link.telegramId());
    }

    public record PairingCode(String code, Instant expiresAt) { }
    public record LinkStatus(boolean linked, String username, String firstName, String lastName, Instant linkedAt) { }
    public record LinkResult(boolean linked, String message) { }
    public record Link(String subject, long telegramId, String username, String firstName, String lastName, Instant linkedAt) { }
    private record PendingLink(String subject, Instant expiresAt, String verifiedEmail) { }
}
