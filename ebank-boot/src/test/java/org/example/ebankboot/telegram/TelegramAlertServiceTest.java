package org.example.ebankboot.telegram;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class TelegramAlertServiceTest {
    private TelegramAlertService alerts;
    private TelegramLinkService links;
    private TelegramBot bot;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE telegram_alert_preference(subject VARCHAR(160) PRIMARY KEY,enabled BOOLEAN NOT NULL)");
        links = mock(TelegramLinkService.class);
        bot = mock(TelegramBot.class);
        ObjectProvider<TelegramBot> provider = mock(ObjectProvider.class);
        when(provider.getObject()).thenReturn(bot);
        when(links.findBySubject("client-1")).thenReturn(Optional.of(new TelegramLinkService.Link("client-1", 12345L, null, null, null, Instant.now())));
        alerts = new TelegramAlertService(jdbc, links, provider);
    }

    @Test
    void alertsRequireExplicitOptInAndContainNoDecisionDetails() throws Exception {
        alerts.decision("client-1", "CR-123", "ACCEPTED");
        verifyNoInteractions(bot);

        alerts.setEnabled("client-1", true);
        alerts.decision("client-1", "CR-123", "ACCEPTED");

        assertThat(alerts.enabled("client-1")).isTrue();
        verify(bot).sendAlert(12345L, "eBank : une décision est disponible pour la demande CR-123. Consultez votre espace eBank.");
    }

    @Test
    void telegramFailureDoesNotBlockPersistedDecision() throws Exception {
        alerts.setEnabled("client-1", true);
        doThrow(new org.telegram.telegrambots.meta.exceptions.TelegramApiException("unavailable"))
                .when(bot).sendAlert(12345L, "eBank : une décision est disponible pour la demande CR-123. Consultez votre espace eBank.");

        alerts.decision("client-1", "CR-123", "REJECTED");

        assertThat(alerts.enabled("client-1")).isTrue();
    }
}
