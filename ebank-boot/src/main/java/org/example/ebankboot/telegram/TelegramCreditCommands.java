package org.example.ebankboot.telegram;

import org.example.ebankboot.credit.CreditPolicy;
import org.example.ebankboot.credit.CreditService;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class TelegramCreditCommands {
    private final TelegramLinkService links;
    private final CreditService credits;
    private final CreditPolicy policy;
    private final CustomerSelfService selfService;
    private final TelegramAlertService alerts;
    private final Map<Long, Pending> pending = new ConcurrentHashMap<>();
    public TelegramCreditCommands(TelegramLinkService links, CreditService credits, CreditPolicy policy,
            CustomerSelfService selfService, TelegramAlertService alerts) {
        this.links = links; this.credits = credits; this.policy = policy; this.selfService = selfService; this.alerts = alerts;
    }

    public Optional<String> handle(long telegramId, long updateId, String text) {
        if (text == null || !text.startsWith("/")) return Optional.empty();
        TelegramLinkService.Link link = links.findByTelegramId(telegramId).orElse(null);
        if (link == null) return Optional.of("Associez d’abord votre compte Telegram depuis eBank.");
        String subject = link.subject();
        String[] parts = text.trim().split("\\s+");
        try {
            return switch (parts[0].toLowerCase()) {
                case "/credit" -> Optional.of(startCredit(telegramId, subject, parts));
                case "/confirmer_credit" -> Optional.of(confirmCredit(telegramId, subject, updateId));
                case "/mes_demandes" -> selfService.answer(subject, "mes demandes");
                case "/notifications" -> selfService.answer(subject, "mes notifications");
                case "/alertes" -> Optional.of(setAlerts(subject, parts));
                default -> Optional.empty();
            };
        } catch (IllegalArgumentException | IllegalStateException exception) { return Optional.of(exception.getMessage()); }
    }

    private String startCredit(long telegramId, String subject, String[] parts) {
        if (parts.length != 3) return "Format : /credit MONTANT MOIS. Confirmez ensuite avec /confirmer_credit.";
        BigDecimal amount = new BigDecimal(parts[1]);
        int months = Integer.parseInt(parts[2]);
        policy.validate(amount, months);
        pending.put(telegramId, new Pending(subject, amount, months, Instant.now().plusSeconds(600)));
        return "Demande de " + amount + " " + policy.currency() + " sur " + months + " mois. Envoyez /confirmer_credit dans les 10 minutes pour l’enregistrer.";
    }

    private String confirmCredit(long telegramId, String subject, long updateId) {
        Pending request = pending.remove(telegramId);
        if (request == null || !request.subject().equals(subject) || request.expiresAt().isBefore(Instant.now()))
            return "Aucune demande en attente de confirmation. Recommencez avec /credit MONTANT MOIS.";
        CreditService.Application saved = credits.createTelegram(subject, request.amount(), request.months(), updateId);
        return "Demande enregistrée : " + saved.reference() + ". Statut : en attente.";
    }

    private String setAlerts(String subject, String[] parts) {
        if (parts.length != 2 || (!"on".equalsIgnoreCase(parts[1]) && !"off".equalsIgnoreCase(parts[1])))
            return "Format : /alertes on ou /alertes off.";
        boolean enabled = "on".equalsIgnoreCase(parts[1]);
        alerts.setEnabled(subject, enabled);
        return enabled ? "Alertes Telegram activées." : "Alertes Telegram désactivées.";
    }

    private record Pending(String subject, BigDecimal amount, int months, Instant expiresAt) { }
}
