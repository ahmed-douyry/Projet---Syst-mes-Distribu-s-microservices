package com.example.ebankservice;

import com.example.ebankservice.controllers.BankAccountController;
import com.example.ebankservice.entities.BankAccount;
import com.example.ebankservice.opening.BankAccountAuditRepository;
import com.example.ebankservice.opening.BusinessRuleRepository;
import com.example.ebankservice.opening.OutboxEventRepository;
import com.example.ebankservice.repositories.BankAccountRepository;
import com.example.ebankservice.serivces.BankAccountService;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BankAccountControllerTest {
    @Mock BankAccountService service;
    @Mock BankAccountRepository accounts;
    @Mock BankAccountAuditRepository audit;
    @Mock OutboxEventRepository outbox;
    @Mock BusinessRuleRepository rules;
    @InjectMocks BankAccountController controller;

    @Test void shouldPreventUnauthorizedAccountAccess() {
        BankAccount account = BankAccount.builder().id("account-1").ownerSubject("client-1").build();
        when(accounts.findById("account-1")).thenReturn(Optional.of(account));
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> controller.mineDetail(jwt("client-2", "CLIENT"), "account-1"));
        assertEquals(404, error.getStatusCode().value());
    }

    @Test void shouldPersistAdminStatusAuditAndOutboxAtomically() {
        BankAccount account = BankAccount.builder().id("account-1").ownerSubject("client-1").status("ACTIVE").build();
        when(accounts.findByIdForUpdate("account-1")).thenReturn(Optional.of(account));
        when(accounts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        BankAccount result = controller.setStatus(jwt("admin-1", "ADMIN"), "account-1", new BankAccountController.StatusUpdate("SUSPENDED", "Review requested"), "correlation-1");
        assertEquals("SUSPENDED", result.getStatus());
        verify(audit).save(argThat(entry -> entry.getOldStatus().equals("ACTIVE") && entry.getNewStatus().equals("SUSPENDED") && entry.getCorrelationId().equals("correlation-1")));
        verify(outbox).save(argThat(event -> event.getEventType().equals("AccountSuspended") && event.getSubject().equals("client-1")));
    }

    @Test void shouldActivateLegacyAccountWithoutStatus() {
        BankAccount account = BankAccount.builder().id("legacy-account").ownerSubject("client-1").build();
        when(accounts.findByIdForUpdate("legacy-account")).thenReturn(Optional.of(account));
        when(accounts.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        BankAccount result = controller.setStatus(jwt("admin-1", "ADMIN"), "legacy-account",
            new BankAccountController.StatusUpdate("ACTIVE", "Legacy status repair"), "correlation-legacy");

        assertEquals("ACTIVE", result.getStatus());
        verify(audit).save(argThat(entry -> entry.getOldStatus().equals("UNKNOWN")
            && entry.getNewStatus().equals("ACTIVE") && entry.getCorrelationId().equals("correlation-legacy")));
        verify(outbox).save(argThat(event -> event.getEventType().equals("AccountActivated")));
    }

    @Test void shouldRejectAccountStatusChangeForClientRole() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> controller.setStatus(jwt("client-1", "CLIENT"), "account-1", new BankAccountController.StatusUpdate("BLOCKED", null), null));
        assertEquals(403, error.getStatusCode().value());
        verifyNoInteractions(accounts, audit, outbox);
    }

    @Test void shouldRejectOutOfRangeBusinessRule() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> controller.updateRule(jwt("admin-1", "ADMIN"), "max-accounts-per-client", new BankAccountController.RuleUpdate("21")));
        assertEquals(400, error.getStatusCode().value());
        verifyNoInteractions(rules);
    }

    @Test void shouldDownloadFictitiousRibOnlyForTheOwner() throws Exception {
        BankAccount account = BankAccount.builder().id("account-1").ownerSubject("client-1").accountNumber("DEMO-MA-1").rib("123456789012345678901234").iban("MA64123456789012345678901234").build();
        when(accounts.findById("account-1")).thenReturn(Optional.of(account));
        byte[] pdf = controller.rib(jwt("client-1", "CLIENT"), "account-1").getBody();
        assertNotNull(pdf);
        String content = new String(pdf, java.nio.charset.StandardCharsets.US_ASCII);
        assertTrue(content.startsWith("%PDF-1.4"));
        assertTrue(content.contains("RIB FICTIF \\(DEMO\\)"));
        assertTrue(content.contains("inutilisable pour des paiements"));
    }

    @Test void shouldDisableDirectAccountCreation() {
        ResponseStatusException error = assertThrows(ResponseStatusException.class, () -> controller.saveBankAccount(BankAccount.builder().id("forged").balance(java.math.BigDecimal.TEN).build()));
        assertEquals(410, error.getStatusCode().value());
        verifyNoInteractions(accounts, audit, outbox);
    }

    private static Jwt jwt(String subject, String role) {
        return Jwt.withTokenValue("test-token").header("alg", "none").subject(subject).claim("realm_access", Map.of("roles", java.util.List.of(role))).build();
    }
}
