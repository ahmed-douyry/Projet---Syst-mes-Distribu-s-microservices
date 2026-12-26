package org.example.ebankboot.notification;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import static org.junit.jupiter.api.Assertions.assertEquals;

@Testcontainers(disabledWithoutDocker = true)
class NotificationPostgresTest {
    @Container static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");
    @BeforeAll static void migrate() { Flyway.configure().dataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword()).locations("classpath:db/migration").load().migrate(); }

    @Test void shouldDeduplicateRetriedEventByStableIdAndAllowLaterKycCycle() throws Exception {
        UUID event = UUID.randomUUID();
        var dataSource = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var service = new NotificationService(new JdbcTemplate(dataSource), org.mockito.Mockito.mock(org.example.ebankboot.telegram.TelegramAlertService.class));
        service.recordOutboxEvent(event, "customer-1", "customer-1", "KycSubmitted");
        service.recordOutboxEvent(event, "customer-1", "customer-1", "KycSubmitted");
        service.recordOutboxEvent(UUID.randomUUID(), "customer-1", "customer-1", "KycSubmitted");
        try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
            try (PreparedStatement query = connection.prepareStatement("SELECT COUNT(*) FROM bank_notification WHERE reference='customer-1' AND decision='KycSubmitted'")) {
                try (ResultSet result = query.executeQuery()) { result.next(); assertEquals(2, result.getInt(1)); }
            }
        }
    }
}
