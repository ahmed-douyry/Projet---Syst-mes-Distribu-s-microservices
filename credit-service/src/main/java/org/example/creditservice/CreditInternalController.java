package org.example.creditservice;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/internal/credit-applications")
public class CreditInternalController {
    private final CreditApplicationService credits;
    private final String token;
    public CreditInternalController(CreditApplicationService credits, @Value("${eb.credit.internal-token:}") String token) {
        this.credits = credits; this.token = token;
    }
    private void authorize(String provided) {
        if (token.isBlank() || provided == null || !MessageDigest.isEqual(token.getBytes(StandardCharsets.UTF_8), provided.getBytes(StandardCharsets.UTF_8)))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
    }
    @PostMapping
    public CreditApplication create(@RequestHeader("X-Ebank-Event-Token") String provided, @RequestBody CreateRequest request) {
        authorize(provided); return credits.create(request.subject(), request.amount(), request.durationMonths());
    }
    @PostMapping("/telegram")
    public CreditApplication createTelegram(@RequestHeader("X-Ebank-Event-Token") String provided, @RequestBody TelegramRequest request) {
        authorize(provided); return credits.createTelegram(request.subject(), request.amount(), request.durationMonths(), request.updateId());
    }
    @GetMapping("/mine")
    public List<CreditApplication> mine(@RequestHeader("X-Ebank-Event-Token") String provided, @RequestParam String subject) {
        authorize(provided); return credits.mine(subject);
    }
    @GetMapping("/mine/{reference}")
    public CreditApplication detail(@RequestHeader("X-Ebank-Event-Token") String provided, @RequestParam String subject, @PathVariable String reference) {
        authorize(provided); return credits.mineByReference(subject, reference);
    }
    @GetMapping
    public List<CreditApplication> all(@RequestHeader("X-Ebank-Event-Token") String provided,
            @RequestParam(required = false) Instant from, @RequestParam(required = false) Instant to) {
        authorize(provided); return credits.all(from, to);
    }
    @PostMapping("/{reference}/decision")
    public CreditApplication decide(@RequestHeader("X-Ebank-Event-Token") String provided, @PathVariable String reference, @RequestBody DecisionRequest request) {
        authorize(provided); return credits.decide(reference, request.decision(), request.reason());
    }
    public record CreateRequest(String subject, BigDecimal amount, int durationMonths) { }
    public record TelegramRequest(String subject, BigDecimal amount, int durationMonths, long updateId) { }
    public record DecisionRequest(String decision, String reason) { }
}
