package org.example.ebankboot.telegram;

import org.example.ebankboot.credit.CreditService;
import org.example.ebankboot.notification.NotificationService;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class CustomerSelfServiceTest {
    @Test
    void requestsUseOnlyAuthenticatedSubject() {
        CreditService credits = mock(CreditService.class);
        NotificationService notifications = mock(NotificationService.class);
        when(credits.mine("client-1")).thenReturn(List.of(new CreditService.Application(
                "CR-123", "client-1", new BigDecimal("10000"), 24, "PENDING", "ANGULAR", Instant.now(), null, null)));
        CustomerSelfService service = new CustomerSelfService(credits, notifications);

        assertThat(service.answer("client-1", "Mes demandes ?").orElseThrow()).contains("CR-123", "en attente");
        verify(credits).mine("client-1");
        verifyNoInteractions(notifications);
    }

    @Test
    void unreadCountIsReadFromNotificationService() {
        CreditService credits = mock(CreditService.class);
        NotificationService notifications = mock(NotificationService.class);
        when(notifications.unreadCount("client-1")).thenReturn(2L);
        CustomerSelfService service = new CustomerSelfService(credits, notifications);

        assertThat(service.answer("client-1", "Combien de notifications non lues ?").orElseThrow()).contains("2");
        verify(notifications).unreadCount("client-1");
        verifyNoInteractions(credits);
    }
}
