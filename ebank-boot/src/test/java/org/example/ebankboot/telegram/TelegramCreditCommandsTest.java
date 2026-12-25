package org.example.ebankboot.telegram;

import org.example.ebankboot.credit.CreditPolicy;
import org.example.ebankboot.credit.CreditService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class TelegramCreditCommandsTest {
    private TelegramCreditCommands commands;
    private TelegramLinkService links;
    private CreditService credits;

    @BeforeEach
    void setUp() {
        links = mock(TelegramLinkService.class);
        credits = mock(CreditService.class);
        var policy = new CreditPolicy(new BigDecimal("5000"), new BigDecimal("500000"), 12, 84, "4.5", "MAD");
        commands = new TelegramCreditCommands(links, credits, policy, mock(CustomerSelfService.class), mock(TelegramAlertService.class));
    }

    @Test
    void unlinkedTelegramAccountCannotCreateCredit() {
        assertThat(commands.handle(12345L, 1L, "/credit 10000 24")).contains("Associez d’abord votre compte Telegram depuis eBank.");
        verifyNoInteractions(credits);
    }

    @Test
    void creditRequiresExplicitConfirmation() {
        when(links.findByTelegramId(12345L)).thenReturn(Optional.of(new TelegramLinkService.Link("client-1", 12345L, null, null, null, Instant.now())));
        when(credits.createTelegram("client-1", new BigDecimal("10000"), 24, 2L))
                .thenReturn(new CreditService.Application("CR-123", "client-1", new BigDecimal("10000"), 24, "PENDING", "TELEGRAM", Instant.now(), null, null));

        assertThat(commands.handle(12345L, 1L, "/credit 10000 24").orElseThrow()).contains("/confirmer_credit");
        verifyNoInteractions(credits);
        assertThat(commands.handle(12345L, 2L, "/confirmer_credit").orElseThrow()).contains("CR-123");
        verify(credits).createTelegram("client-1", new BigDecimal("10000"), 24, 2L);
    }
}
