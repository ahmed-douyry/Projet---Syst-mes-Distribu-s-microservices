package org.example.ebankboot.notification;

import org.example.ebankboot.telegram.TelegramAlertService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class NotificationServiceTest {
    private NotificationService service;
    private TelegramAlertService alerts;

    @BeforeEach
    void setUp() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE bank_notification(id UUID PRIMARY KEY,subject VARCHAR(160),reference VARCHAR(128),decision VARCHAR(80),message VARCHAR(1000),created_at TIMESTAMP WITH TIME ZONE,read_at TIMESTAMP WITH TIME ZONE)");
        alerts = mock(TelegramAlertService.class);
        service = new NotificationService(jdbc, alerts);
    }

    @Test
    void decisionIsIdempotentAndIsolated() {
        service.decision("client-1", "CR-123", "ACCEPTED");
        service.decision("client-1", "CR-123", "ACCEPTED");

        assertThat(service.mine("client-1")).hasSize(1);
        assertThat(service.mine("client-2")).isEmpty();
        assertThat(service.unreadCount("client-1")).isEqualTo(1);
        verify(alerts).decision("client-1", "CR-123", "ACCEPTED");
    }

    @Test
    void readActionsNeverModifyAnotherClientsNotifications() {
        service.decision("client-1", "CR-123", "ACCEPTED");
        service.decision("client-2", "CR-456", "REJECTED");
        UUID firstId = service.mine("client-1").getFirst().id();

        assertThatThrownBy(() -> service.markRead("client-2", firstId)).isInstanceOf(IllegalArgumentException.class);
        service.markAllRead("client-1");

        assertThat(service.unreadCount("client-1")).isZero();
        assertThat(service.unreadCount("client-2")).isEqualTo(1);
    }

    @Test
    void outboxDeliveryIsIdempotentAndSupportsFullEventNames() {
        UUID eventId = UUID.randomUUID();
        service.recordOutboxEvent(eventId, "client-1", "request-123", "AccountOpeningApproved");
        service.recordOutboxEvent(eventId, "client-1", "request-123", "AccountOpeningApproved");

        assertThat(service.mine("client-1")).hasSize(1);
        assertThat(service.mine("client-1").getFirst().decision()).isEqualTo("AccountOpeningApproved");
    }
}
