package org.example.creditservice;

import java.math.BigDecimal;
import java.time.Instant;

public record CreditApplication(String reference, String clientId, BigDecimal amount, int durationMonths,
                                String status, String channel, Instant createdAt, Instant decidedAt, String decisionReason) { }
