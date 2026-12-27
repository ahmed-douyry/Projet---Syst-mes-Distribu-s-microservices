package org.example.creditnotifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetSocketAddress;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import com.sun.net.httpserver.HttpServer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class CreditNotificationPostgresTest {
    @Container static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @Test void shouldRollbackDeliveryUntilNotificationBridgeRecovers() throws Exception {
        var dataSource = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        Flyway.configure().dataSource(dataSource).load().migrate();
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        var transactions = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        AtomicInteger responseStatus = new AtomicInteger(503);
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/events", exchange -> {
            exchange.getRequestBody().readAllBytes();
            exchange.sendResponseHeaders(responseStatus.get(), -1);
            exchange.close();
        });
        server.start();
        try {
            var consumer = new CreditDecisionConsumer(jdbc, "http://127.0.0.1:" + server.getAddress().getPort() + "/events", "test-token", RestClient.create());
            var record = new ConsumerRecord<String, String>("ebank.credit.events", 0, 1, "CR-123",
                    UUID.randomUUID() + "|CR-123|client-1|DECIDED|ACCEPTED|ANGULAR");
            assertThatThrownBy(() -> transactions.execute(status -> { consumer.consume(record); return null; })).isInstanceOf(Exception.class);
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_notification_delivery", Long.class)).isZero();
            responseStatus.set(204);
            transactions.execute(status -> { consumer.consume(record); return null; });
            transactions.execute(status -> { consumer.consume(record); return null; });
            assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_notification_delivery", Long.class)).isEqualTo(1);
        } finally { server.stop(0); }
    }
}
