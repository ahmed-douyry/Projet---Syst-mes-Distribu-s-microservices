package org.example.ebankboot.telegram;

import org.example.ebankboot.agents.EbankAIAgent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.beans.factory.ObjectProvider;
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
    private TelegramBot bot;

    @BeforeEach
    void setUp() {
        jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE telegram_link(subject VARCHAR(160) PRIMARY KEY,telegram_id BIGINT UNIQUE NOT NULL,username VARCHAR(160),first_name VARCHAR(160),last_name VARCHAR(160),linked_at TIMESTAMP WITH TIME ZONE NOT NULL,verified_email VARCHAR(320))");
        jdbc.execute("CREATE TABLE telegram_pairing_code(code VARCHAR(8) PRIMARY KEY,subject VARCHAR(160) NOT NULL,expires_at TIMESTAMP WITH TIME ZONE NOT NULL,verified_email VARCHAR(320))");
        jdbc.execute("CREATE TABLE telegram_alert_preference(subject VARCHAR(160) PRIMARY KEY,enabled BOOLEAN NOT NULL)");
        jdbc.execute("CREATE TABLE telegram_message(id UUID PRIMARY KEY,subject VARCHAR(160) NOT NULL,telegram_id BIGINT NOT NULL,source VARCHAR(16),sender VARCHAR(16),content VARCHAR(8192),telegram_update_id BIGINT UNIQUE,correlation_id UUID UNIQUE,status VARCHAR(16),created_at TIMESTAMP WITH TIME ZONE)");
        links = new TelegramLinkService(jdbc);
        agent = mock(EbankAIAgent.class);
        personalAccounts = mock(PersonalAccountLookup.class);
        CustomerSelfService selfService = mock(CustomerSelfService.class);
        when(selfService.answer(anyString(), anyString())).thenReturn(java.util.Optional.empty());
        bot = mock(TelegramBot.class);
        @SuppressWarnings("unchecked") ObjectProvider<TelegramBot> provider = mock(ObjectProvider.class);
        lenient().when(provider.getObject()).thenReturn(bot);
        conversations = new TelegramConversationService(jdbc, links, agent, personalAccounts, selfService, provider);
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

        assertThat(answer).contains("connectez-vous à eBank");
        verifyNoInteractions(agent);
    }

    @Test
    void telegramAccountQuestionDoesNotUseEmailAsIdentity() {
        links.updateVerifiedEmail("client-1", "verified@example.test");
        when(personalAccounts.isPersonalAccountsQuestion("liste de compte")).thenReturn(true);

        String answer = conversations.telegramMessage(123L, 101L, "liste de compte");

        assertThat(answer).contains("connectez-vous à eBank");
        verify(personalAccounts, never()).answerAuthenticated(any());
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
        try {
            verify(bot).sendAlert(123L, "Vous (web) : Et mes comptes ?");
            verify(bot).sendAlert(123L, "Assistant (web) : Réponse");
        } catch (org.telegram.telegrambots.meta.exceptions.TelegramApiException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void authenticatedWebAccountAnswerIsRelayedToLinkedTelegram() throws Exception {
        when(personalAccounts.isPersonalAccountsQuestion("Mon solde")).thenReturn(true);
        var jwt = mock(org.springframework.security.oauth2.jwt.Jwt.class);
        when(jwt.getSubject()).thenReturn("client-1");
        when(personalAccounts.answerAuthenticated(jwt)).thenReturn("Solde : 1 000");

        conversations.webMessage("client-1", "Mon solde", UUID.randomUUID(), jwt);

        verify(bot).sendAlert(123L, "Assistant (web) : Solde : 1 000");
        verifyNoInteractions(agent);
    }

    @Test
    void webAccountAnswerRejectsAnotherSubject() {
        when(personalAccounts.isPersonalAccountsQuestion("Mon solde")).thenReturn(true);
        var jwt = mock(org.springframework.security.oauth2.jwt.Jwt.class);
        when(jwt.getSubject()).thenReturn("client-2");

        var answer = conversations.webMessage("client-1", "Mon solde", UUID.randomUUID(), jwt);

        assertThat(answer.content()).contains("Accès aux comptes refusé");
        verify(personalAccounts, never()).answerAuthenticated(any());
    }
}
