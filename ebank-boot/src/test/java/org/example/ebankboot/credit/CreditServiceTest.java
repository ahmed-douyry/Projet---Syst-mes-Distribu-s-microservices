package org.example.ebankboot.credit;

import org.example.ebankboot.notification.NotificationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.math.BigDecimal;
import java.util.UUID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CreditServiceTest {
    private CreditService credits;
    private NotificationService notifications;

    @BeforeEach void setUp() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE credit_application(reference VARCHAR(40) PRIMARY KEY,subject VARCHAR(160),amount DECIMAL(19,2),duration_months INT,status VARCHAR(16),channel VARCHAR(16),created_at TIMESTAMP WITH TIME ZONE,decided_at TIMESTAMP WITH TIME ZONE,decision_reason VARCHAR(1000))");
        jdbc.execute("ALTER TABLE credit_application ADD COLUMN telegram_update_id BIGINT UNIQUE");
        jdbc.execute("CREATE TABLE bank_notification(id UUID PRIMARY KEY,subject VARCHAR(160),reference VARCHAR(40),decision VARCHAR(16),message VARCHAR(1000),created_at TIMESTAMP WITH TIME ZONE,read_at TIMESTAMP WITH TIME ZONE,CONSTRAINT uq_notification_decision UNIQUE(reference,decision))");
        notifications = new NotificationService(jdbc, org.mockito.Mockito.mock(org.example.ebankboot.telegram.TelegramAlertService.class));
        credits = new CreditService(jdbc, new CreditPolicy(new BigDecimal("5000"), new BigDecimal("500000"), 12, 84, "4.5", "MAD"), notifications);
    }

    @Test void decisionCreatesOnePersistentNotificationForOwner() {
        var created = credits.create("client-1", new BigDecimal("10000"), 24, "ANGULAR");
        assertThat(credits.mine("client-1")).hasSize(1);
        assertThat(credits.mine("client-2")).isEmpty();
        credits.decide(created.reference(), "ACCEPTED", "Dossier complet");
        credits.decide(created.reference(), "ACCEPTED", "Dossier complet");
        assertThat(notifications.mine("client-1")).hasSize(1);
        assertThat(notifications.unreadCount("client-1")).isEqualTo(1);
        assertThat(notifications.mine("client-2")).isEmpty();
        notifications.markRead("client-1", notifications.mine("client-1").getFirst().id());
        assertThat(notifications.unreadCount("client-1")).isZero();
    }

    @Test void otherClientCannotReadApplication() {
        var created = credits.create("client-1", new BigDecimal("10000"), 24, "ANGULAR");
        assertThatThrownBy(() -> credits.mineByReference("client-2", created.reference())).isInstanceOf(IllegalArgumentException.class);
    }

    @Test void repeatedTelegramUpdateCreatesOnlyOneApplication() {
        var first = credits.createTelegram("client-1", new BigDecimal("10000"), 24, 777L);
        var repeated = credits.createTelegram("client-1", new BigDecimal("10000"), 24, 777L);

        assertThat(repeated.reference()).isEqualTo(first.reference());
        assertThat(credits.mine("client-1")).hasSize(1);
    }

    @Test void shouldRejectDecisionWithoutReason() {
        var created = credits.create("client-1", new BigDecimal("10000"), 24, "ANGULAR");
        assertThatThrownBy(() -> credits.decide(created.reference(), "REJECTED", " "))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(credits.mineByReference("client-1", created.reference()).status()).isEqualTo("PENDING");
        assertThat(notifications.mine("client-1")).isEmpty();
    }
}
