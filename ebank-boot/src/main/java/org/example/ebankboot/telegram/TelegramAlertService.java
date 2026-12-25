package org.example.ebankboot.telegram;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class TelegramAlertService {
    private final JdbcTemplate jdbc;
    private final TelegramLinkService links;
    private final ObjectProvider<TelegramBot> bot;
    public TelegramAlertService(JdbcTemplate jdbc, TelegramLinkService links, ObjectProvider<TelegramBot> bot) {
        this.jdbc = jdbc; this.links = links; this.bot = bot;
    }
    public boolean enabled(String subject) {
        return jdbc.query("SELECT enabled FROM telegram_alert_preference WHERE subject=?", (rs, row) -> rs.getBoolean(1), subject)
                .stream().findFirst().orElse(false);
    }
    public void setEnabled(String subject, boolean enabled) {
        if (enabled && links.findBySubject(subject).isEmpty()) throw new IllegalStateException("Associez Telegram avant d’activer les alertes.");
        boolean postgres = Boolean.TRUE.equals(jdbc.execute((org.springframework.jdbc.core.ConnectionCallback<Boolean>)
                connection -> connection.getMetaData().getDatabaseProductName().equalsIgnoreCase("PostgreSQL")));
        if (postgres) {
            jdbc.update("INSERT INTO telegram_alert_preference(subject,enabled) VALUES(?,?) ON CONFLICT(subject) DO UPDATE SET enabled=EXCLUDED.enabled", subject, enabled);
        } else {
            jdbc.update("MERGE INTO telegram_alert_preference(subject,enabled) KEY(subject) VALUES(?,?)", subject, enabled);
        }
    }
    public void decision(String subject, String reference, String status) {
        if (!enabled(subject)) return;
        links.findBySubject(subject).ifPresent(link -> {
            try { bot.getObject().sendAlert(link.telegramId(), "eBank : une décision est disponible pour la demande " + reference + ". Consultez votre espace eBank."); }
            catch (Exception ignored) { /* The persisted decision remains available in eBank. */ }
        });
    }
}
