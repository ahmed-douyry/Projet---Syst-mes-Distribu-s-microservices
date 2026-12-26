package org.example.ebankboot.telegram;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/telegram")
public class TelegramLinkController {

    private final TelegramLinkService telegramLinkService;
    private final TelegramConversationService conversations;
    private final TelegramAlertService alerts;
    private final VerifiedEmailResolver emailResolver;
    private final boolean botAvailable;
    private final String botUsername;

    public TelegramLinkController(TelegramLinkService telegramLinkService, TelegramConversationService conversations, TelegramAlertService alerts,
            VerifiedEmailResolver emailResolver,
            @Value("${telegram.enabled:false}") boolean telegramEnabled,
            @Value("${telegram.token:}") String telegramToken,
            @Value("${telegram.username:EbankAIAgent2026Bot}") String telegramUsername) {
        this.telegramLinkService = telegramLinkService;
        this.conversations = conversations;
        this.alerts = alerts;
        this.emailResolver = emailResolver;
        this.botUsername = telegramUsername == null ? "" : telegramUsername.replaceFirst("^@", "");
        this.botAvailable = telegramEnabled && telegramToken != null && !telegramToken.isBlank()
                && this.botUsername.matches("[A-Za-z0-9_]{5,32}");
    }

    @GetMapping("/availability")
    public Availability availability() { return new Availability(botAvailable, botAvailable ? botUsername : null); }

    @GetMapping("/link")
    public TelegramLinkService.LinkStatus linkStatus(@AuthenticationPrincipal Jwt jwt) {
        return telegramLinkService.status(jwt.getSubject());
    }

    @PostMapping("/link-code")
    public TelegramLinkService.PairingCode createLinkCode(@AuthenticationPrincipal Jwt jwt) {
        org.example.ebankboot.credit.JwtRoles.require(jwt, "CLIENT");
        if (!botAvailable) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                "Le bot Telegram n'est pas configuré pour cet environnement.");
        return telegramLinkService.createPairingCode(jwt.getSubject(), emailResolver.resolve(jwt));
    }

    @PostMapping("/link-identity")
    public void refreshIdentity(@AuthenticationPrincipal Jwt jwt) {
        org.example.ebankboot.credit.JwtRoles.require(jwt, "CLIENT");
        telegramLinkService.updateVerifiedEmail(jwt.getSubject(), emailResolver.resolve(jwt));
    }

    @org.springframework.web.bind.annotation.DeleteMapping("/link")
    public void unlink(@AuthenticationPrincipal Jwt jwt) {
        conversations.close(jwt.getSubject());
        telegramLinkService.unlink(jwt.getSubject());
    }
    @GetMapping("/alerts")
    public AlertStatus alerts(@AuthenticationPrincipal Jwt jwt) { return new AlertStatus(alerts.enabled(jwt.getSubject())); }

    @org.springframework.web.bind.annotation.PutMapping("/alerts")
    public AlertStatus setAlerts(@AuthenticationPrincipal Jwt jwt, @org.springframework.web.bind.annotation.RequestBody AlertStatus value) {
        alerts.setEnabled(jwt.getSubject(), value.enabled());
        return value;
    }

    public record AlertStatus(boolean enabled) { }
    public record Availability(boolean enabled, String username) { }

}
