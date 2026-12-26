package com.example.ebankservice;
import com.example.ebankservice.opening.OutboxEvent;import org.junit.jupiter.api.Test;import static org.junit.jupiter.api.Assertions.*;
class OutboxEventTest {@Test void shouldIncreaseAttemptsAndScheduleRetryAfterFailure(){var event=new OutboxEvent("AccountOpeningApproved","request-1","subject-1","{}");event.failed("unavailable");assertEquals(1,event.getAttempts());assertNotNull(event.getNextAttemptAt());assertEquals("unavailable",event.getLastError());} }
