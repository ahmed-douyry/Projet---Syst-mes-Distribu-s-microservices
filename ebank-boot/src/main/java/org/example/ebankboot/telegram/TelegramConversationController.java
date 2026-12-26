package org.example.ebankboot.telegram;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/telegram/conversation")
public class TelegramConversationController {
    private final TelegramConversationService service;
    public TelegramConversationController(TelegramConversationService service) {
        this.service = service;
    }

    @GetMapping("/messages")
    public List<TelegramConversationService.Message> history(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) Instant before) {
        return service.history(jwt.getSubject(), before);
    }

    @PostMapping("/messages")
    public TelegramConversationService.Message send(@AuthenticationPrincipal Jwt jwt, @RequestBody SendRequest request) {
        return service.webMessage(jwt.getSubject(), request.content(), request.correlationId(), jwt);
    }

    @GetMapping(value = "/events", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter events(@AuthenticationPrincipal Jwt jwt) { return service.stream(jwt.getSubject()); }

    public record SendRequest(String content, UUID correlationId) { }
}
