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
        TelegramLinkService.PairingCode pairingCode = service.createPairingCode("keycloak-user-1", "client@example.test");

        TelegramLinkService.LinkResult result = service.link(pairingCode.code(), 123456L, "client_telegram");

        assertThat(result.linked()).isTrue();
        assertThat(service.status("keycloak-user-1").linked()).isTrue();
        assertThat(service.status("keycloak-user-1").username()).isEqualTo("client_telegram");
        assertThat(service.verifiedEmail(service.findByTelegramId(123456L).orElseThrow())).isEqualTo("client@example.test");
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

    @Test
    void refreshesVerifiedIdentityOnlyForCurrentLink() {
        TelegramLinkService service = service();
        service.link(service.createPairingCode("keycloak-user-1").code(), 123456L, "client_telegram");
        service.updateVerifiedEmail("keycloak-user-1", "verified@example.test");
        assertThat(service.verifiedEmail(service.findByTelegramId(123456L).orElseThrow()))
                .isEqualTo("verified@example.test");
        service.unlink("keycloak-user-1");
        assertThat(service.findByTelegramId(123456L)).isEmpty();
    }

    @Test
    void pairingCodeSurvivesServiceRestart() {
        var jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE telegram_link (subject VARCHAR(160) PRIMARY KEY, telegram_id BIGINT NOT NULL UNIQUE, username VARCHAR(160), first_name VARCHAR(160), last_name VARCHAR(160), linked_at TIMESTAMP WITH TIME ZONE NOT NULL, verified_email VARCHAR(320))");
        jdbc.execute("CREATE TABLE telegram_pairing_code (code VARCHAR(8) PRIMARY KEY, subject VARCHAR(160) NOT NULL, expires_at TIMESTAMP WITH TIME ZONE NOT NULL, verified_email VARCHAR(320))");
        jdbc.execute("CREATE TABLE telegram_alert_preference (subject VARCHAR(160) PRIMARY KEY, enabled BOOLEAN NOT NULL)");
        String code = new TelegramLinkService(jdbc).createPairingCode("keycloak-user-1").code();

        assertThat(new TelegramLinkService(jdbc).link(code, 123456L, "client_telegram").linked()).isTrue();
        assertThat(new TelegramLinkService(jdbc).link(code, 123456L, "client_telegram").linked()).isFalse();
    }
    private TelegramLinkService service() {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        var jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE telegram_link (subject VARCHAR(160) PRIMARY KEY, telegram_id BIGINT NOT NULL UNIQUE, username VARCHAR(160), first_name VARCHAR(160), last_name VARCHAR(160), linked_at TIMESTAMP WITH TIME ZONE NOT NULL, verified_email VARCHAR(320))");
        jdbc.execute("CREATE TABLE telegram_pairing_code (code VARCHAR(8) PRIMARY KEY, subject VARCHAR(160) NOT NULL, expires_at TIMESTAMP WITH TIME ZONE NOT NULL, verified_email VARCHAR(320))");
        jdbc.execute("CREATE TABLE telegram_alert_preference (subject VARCHAR(160) PRIMARY KEY, enabled BOOLEAN NOT NULL)");
        return new TelegramLinkService(jdbc);
    }
}
