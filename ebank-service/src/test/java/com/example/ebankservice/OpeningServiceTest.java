package com.example.ebankservice;

import com.example.ebankservice.entities.BankAccount;
import com.example.ebankservice.feign.CustomerRestClient;
import com.example.ebankservice.models.ProfileEligibility;
import com.example.ebankservice.opening.*;
import com.example.ebankservice.repositories.BankAccountRepository;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class OpeningServiceTest {
    @Mock OpeningRequestRepository requests;
    @Mock BankAccountRepository accounts;
    @Mock CustomerRestClient customers;
    @Mock AccountOpeningDecisionRepository history;
    @Mock OutboxEventRepository outbox;
    @Mock BusinessRuleRepository rules;
    @InjectMocks OpeningService service;
    @Captor ArgumentCaptor<BankAccount> accountCaptor;
    @Captor ArgumentCaptor<OutboxEvent> eventCaptor;

    @BeforeEach void configureRules() {
        ReflectionTestUtils.setField(service, "maxAccounts", 5);
        ReflectionTestUtils.setField(service, "withdrawalLimit", new BigDecimal("5000.00"));
        ReflectionTestUtils.setField(service, "transferLimit", new BigDecimal("20000.00"));
        ReflectionTestUtils.setField(service, "savingsRate", new BigDecimal("2.00"));
    }

    @Test void shouldCreateOpeningRequest() {
        when(requests.findByOwnerSubjectAndIdempotencyKey("client-1", "request-1")).thenReturn(Optional.empty());
        when(customers.getEligibility("client-1")).thenReturn(new ProfileEligibility(true, "VERIFIED"));
        when(requests.countByOwnerSubjectAndStatus("client-1", OpeningStatus.PENDING)).thenReturn(0L);
        when(accounts.countByOwnerSubject("client-1")).thenReturn(0L);
        when(requests.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        OpeningDtos.View result = service.create("client-1", "request-1", new OpeningDtos.Create(AccountType.CURRENT_ACCOUNT, "MAD"));

        assertEquals(OpeningStatus.PENDING, result.status());
        verify(history).save(any(AccountOpeningDecision.class));
        verify(outbox).save(eventCaptor.capture());
        assertEquals("AccountOpeningRequested", eventCaptor.getValue().getEventType());
    }

    @Test void shouldRejectIncompleteCustomerProfile() {
        when(requests.findByOwnerSubjectAndIdempotencyKey("client-1", "request-1")).thenReturn(Optional.empty());
        when(customers.getEligibility("client-1")).thenReturn(new ProfileEligibility(false, "NOT_STARTED"));

        assertThrows(IllegalStateException.class, () -> service.create("client-1", "request-1", new OpeningDtos.Create(AccountType.CURRENT_ACCOUNT, "MAD")));
        verifyNoInteractions(accounts, history, outbox);
    }

    @Test void shouldRejectWhenAccountLimitIsReached() {
        when(requests.findByOwnerSubjectAndIdempotencyKey("client-1", "request-1")).thenReturn(Optional.empty());
        when(customers.getEligibility("client-1")).thenReturn(new ProfileEligibility(true, "VERIFIED"));
        when(requests.countByOwnerSubjectAndStatus("client-1", OpeningStatus.PENDING)).thenReturn(0L);
        when(accounts.countByOwnerSubject("client-1")).thenReturn(5L);

        assertThrows(IllegalStateException.class, () -> service.create("client-1", "request-1", new OpeningDtos.Create(AccountType.CURRENT_ACCOUNT, "MAD")));
        verify(requests, never()).saveAndFlush(any());
    }

    @Test void shouldApproveOpeningRequestAndCreateAccountAfterApproval() {
        OpeningRequest request = new OpeningRequest("client-1", AccountType.CURRENT_ACCOUNT, "MAD", "request-1");
        when(requests.lockById(request.getId())).thenReturn(Optional.of(request));
        when(customers.getEligibility("client-1")).thenReturn(new ProfileEligibility(true, "VERIFIED"));
        when(accounts.countByOwnerSubject("client-1")).thenReturn(0L);
        when(rules.findById(any())).thenReturn(Optional.empty());

        OpeningDtos.View result = service.decide(request.getId(), "advisor-1", new OpeningDtos.Decision(OpeningStatus.APPROVED, null));

        assertEquals(OpeningStatus.APPROVED, result.status());
        assertNotNull(result.accountId());
        verify(accounts).save(accountCaptor.capture());
        BankAccount created = accountCaptor.getValue();
        assertEquals("client-1", created.getOwnerSubject());
        assertEquals(BigDecimal.ZERO, created.getBalance());
        assertEquals("ACTIVE", created.getStatus());
        assertNotNull(created.getRib());
        assertNotNull(created.getIban());
        verify(outbox, times(3)).save(eventCaptor.capture());
        assertTrue(eventCaptor.getAllValues().stream().anyMatch(event -> event.getEventType().equals("BankAccountCreated")));
        assertTrue(eventCaptor.getAllValues().stream().anyMatch(event -> event.getEventType().equals("BankAccountActivated")));
    }

    @Test void shouldRejectRequestWithoutReason() {
        OpeningRequest request = new OpeningRequest("client-1", AccountType.CURRENT_ACCOUNT, "MAD", "request-1");
        when(requests.lockById(request.getId())).thenReturn(Optional.of(request));

        assertThrows(IllegalArgumentException.class, () -> service.decide(request.getId(), "advisor-1", new OpeningDtos.Decision(OpeningStatus.REJECTED, " ")));
        verifyNoInteractions(accounts, customers, history, outbox);
    }

    @Test void shouldCancelPendingRequest() {
        OpeningRequest request = new OpeningRequest("client-1", AccountType.CURRENT_ACCOUNT, "MAD", "request-1");
        when(requests.lockById(request.getId())).thenReturn(Optional.of(request));

        OpeningDtos.View result = service.cancel("client-1", request.getId());

        assertEquals(OpeningStatus.CANCELLED, result.status());
        verify(history).save(any(AccountOpeningDecision.class));
        verify(outbox).save(eventCaptor.capture());
        assertEquals("AccountOpeningCancelled", eventCaptor.getValue().getEventType());
    }

    @Test void shouldPreventDoubleApproval() {
        OpeningRequest request = new OpeningRequest("client-1", AccountType.CURRENT_ACCOUNT, "MAD", "request-1");
        request.decide(OpeningStatus.APPROVED, null, "advisor-1");
        when(requests.lockById(request.getId())).thenReturn(Optional.of(request));

        assertThrows(IllegalStateException.class, () -> service.decide(request.getId(), "advisor-2", new OpeningDtos.Decision(OpeningStatus.APPROVED, null)));
        verifyNoInteractions(accounts, customers, history, outbox);
    }
}
