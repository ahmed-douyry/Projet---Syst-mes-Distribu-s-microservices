package org.example.ebankboot.telegram;

import org.example.ebankboot.agents.EbankAIAgent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class TelegramConversationServiceTest {
    private JdbcTemplate jdbc;
    private TelegramLinkService links;
    private EbankAIAgent agent;
    private PersonalAccountLookup personalAccounts;
    private TelegramConversationService conversations;

    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE telegram_link(subject VARCHAR(160) PRIMARY KEY,telegram_id BIGINT UNIQUE NOT NULL,username VARCHAR(160),first_name VARCHAR(160),last_name VARCHAR(160),linked_at TIMESTAMP WITH TIME ZONE NOT NULL)");
        jdbc.execute("CREATE TABLE telegram_alert_preference(subject VARCHAR(160) PRIMARY KEY,enabled BOOLEAN NOT NULL)");
        jdbc.execute("CREATE TABLE telegram_message(id UUID PRIMARY KEY,subject VARCHAR(160) NOT NULL,telegram_id BIGINT NOT NULL,source VARCHAR(16),sender VARCHAR(16),content VARCHAR(8192),telegram_update_id BIGINT UNIQUE,correlation_id UUID UNIQUE,status VARCHAR(16),created_at TIMESTAMP WITH TIME ZONE)");
        links = new TelegramLinkService(jdbc);
        agent = mock(EbankAIAgent.class);
        personalAccounts = mock(PersonalAccountLookup.class);
        CustomerSelfService selfService = mock(CustomerSelfService.class);
        when(selfService.answer(anyString(), anyString())).thenReturn(java.util.Optional.empty());
        conversations = new TelegramConversationService(jdbc, links, agent, personalAccounts, selfService);
        links.link(links.createPairingCode("client-1").code(), 123L, "client_1");
    }

    @Test
    void telegramUpdateIsProcessedOnlyOnce() {
        when(agent.chat(eq("Bonjour"), anyString())).thenReturn("Bonjour à vous");
        assertThat(conversations.telegramMessage(123L, 99L, "Bonjour")).isEqualTo("Bonjour à vous");
        assertThat(conversations.telegramMessage(123L, 99L, "Bonjour")).isNull();
        assertThat(conversations.history("client-1", null)).hasSize(2);
        verify(agent, times(1)).chat(eq("Bonjour"), anyString());
    }

    @Test
    void historyRequiresCurrentLink() {
        assertThrows(IllegalStateException.class, () -> conversations.history("client-2", null));
        links.unlink("client-1");
        assertThrows(IllegalStateException.class, () -> conversations.history("client-1", null));
    }

    @Test
    void telegramBalanceQuestionDoesNotRequestCustomerIdFromModel() {
        when(personalAccounts.isPersonalAccountsQuestion("Mon solde")).thenReturn(true);

        String answer = conversations.telegramMessage(123L, 100L, "Mon solde");

        assertThat(answer).contains("espace eBank connecté");
        verifyNoInteractions(agent);
    }

    @Test
    void webAndTelegramShareConversationContext() {
        when(agent.chat(anyString(), anyString())).thenReturn("Réponse");
        conversations.telegramMessage(123L, 1L, "Solde");
        conversations.webMessage("client-1", "Et mes comptes ?", UUID.randomUUID());
        var captor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(agent, times(2)).chat(anyString(), captor.capture());
        assertThat(captor.getAllValues()).containsOnly(captor.getAllValues().getFirst());
        assertThat(conversations.history("client-1", null)).hasSize(4);
    }
}
