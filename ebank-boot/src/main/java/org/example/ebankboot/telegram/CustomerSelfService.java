package org.example.ebankboot.telegram;

import org.example.ebankboot.credit.CreditService;
import org.example.ebankboot.notification.NotificationService;
import org.springframework.stereotype.Service;
import java.text.Normalizer;
import java.util.Locale;
import java.util.Optional;

@Service
public class CustomerSelfService {
    private final CreditService credits;
    private final NotificationService notifications;

    public CustomerSelfService(CreditService credits, NotificationService notifications) {
        this.credits = credits;
        this.notifications = notifications;
    }

    public Optional<String> answer(String subject, String question) {
        String normalized = Normalizer.normalize(question.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").replaceAll("[?.!]", "").trim();
        if (normalized.matches("(?:mes demandes|suivre mes demandes|liste de mes demandes|etat de mes demandes|mes demandes de credit)"))
            return Optional.of(requests(subject));
        if (normalized.matches("(?:mes notifications|notifications|mes notifications bancaires)"))
            return Optional.of(notifications(subject));
        if (normalized.matches("(?:combien de notifications non lues|nombre de notifications non lues)"))
            return Optional.of("Vous avez " + notifications.unreadCount(subject) + " notification(s) non lue(s).");
        return Optional.empty();
    }

    private String requests(String subject) {
        var list = credits.mine(subject).stream().limit(5).toList();
        if (list.isEmpty()) return "Vous n’avez aucune demande de crédit enregistrée.";
        StringBuilder response = new StringBuilder("Vos dernières demandes de crédit :");
        list.forEach(item -> response.append("\n").append(item.reference()).append(" : ").append(switch (item.status()) {
            case "ACCEPTED" -> "acceptée";
            case "REJECTED" -> "refusée";
            default -> "en attente";
        }));
        return response.toString();
    }

    private String notifications(String subject) {
        var list = notifications.mine(subject).stream().limit(5).toList();
        if (list.isEmpty()) return "Vous n’avez aucune notification enregistrée.";
        StringBuilder response = new StringBuilder("Vos dernières notifications :");
        list.forEach(item -> response.append("\n").append(item.message()));
        return response.toString();
    }
}
