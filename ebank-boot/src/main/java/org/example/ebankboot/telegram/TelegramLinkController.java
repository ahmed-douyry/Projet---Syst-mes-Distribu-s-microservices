package org.example.ebankboot.telegram;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/telegram")
public class TelegramLinkController {

    private final TelegramLinkService telegramLinkService;
    private final TelegramConversationService conversations;
    private final TelegramAlertService alerts;

    public TelegramLinkController(TelegramLinkService telegramLinkService, TelegramConversationService conversations, TelegramAlertService alerts) {
        this.telegramLinkService = telegramLinkService;
        this.conversations = conversations;
        this.alerts = alerts;
    }

    @GetMapping("/link")
    public TelegramLinkService.LinkStatus linkStatus(@AuthenticationPrincipal Jwt jwt) {
        return telegramLinkService.status(jwt.getSubject());
    }

    @PostMapping("/link-code")
    public TelegramLinkService.PairingCode createLinkCode(@AuthenticationPrincipal Jwt jwt) {
        return telegramLinkService.createPairingCode(jwt.getSubject());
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

}
