package org.example.ebankboot.telegram;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class TelegramLinkServiceTest {

    @Test
    void linksTelegramAccountWithSingleUsePairingCode() {
        TelegramLinkService service = service();
        TelegramLinkService.PairingCode pairingCode = service.createPairingCode("keycloak-user-1");

        TelegramLinkService.LinkResult result = service.link(pairingCode.code(), 123456L, "client_telegram");

        assertThat(result.linked()).isTrue();
        assertThat(service.status("keycloak-user-1").linked()).isTrue();
        assertThat(service.status("keycloak-user-1").username()).isEqualTo("client_telegram");
        assertThat(service.link(pairingCode.code(), 123456L, "client_telegram").linked()).isFalse();
    }

    @Test
    void rejectsTelegramAccountAlreadyBoundToDifferentEbankUser() {
        TelegramLinkService service = service();
        TelegramLinkService.PairingCode firstCode = service.createPairingCode("keycloak-user-1");
        TelegramLinkService.PairingCode secondCode = service.createPairingCode("keycloak-user-2");
        service.link(firstCode.code(), 123456L, "client_telegram");

        TelegramLinkService.LinkResult result = service.link(secondCode.code(), 123456L, "client_telegram");

        assertThat(result.linked()).isFalse();
        assertThat(service.status("keycloak-user-2").linked()).isFalse();
    }

    @Test
    void rejectsUnknownPairingCode() {
        TelegramLinkService service = service();

        TelegramLinkService.LinkResult result = service.link("00000000", 123456L, "client_telegram");

        assertThat(result.linked()).isFalse();
        assertThat(service.status("keycloak-user-1").linked()).isFalse();
    }
    private TelegramLinkService service() {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE telegram_link (subject VARCHAR(160) PRIMARY KEY, telegram_id BIGINT NOT NULL UNIQUE, username VARCHAR(160), first_name VARCHAR(160), last_name VARCHAR(160), linked_at TIMESTAMP WITH TIME ZONE NOT NULL)");
        jdbc.execute("CREATE TABLE telegram_alert_preference (subject VARCHAR(160) PRIMARY KEY, enabled BOOLEAN NOT NULL)");
        return new TelegramLinkService(jdbc);
    }
}
