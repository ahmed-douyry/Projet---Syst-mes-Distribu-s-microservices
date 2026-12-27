package org.example.creditnotifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import com.sun.net.httpserver.HttpServer;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.client.RestClient;

class CreditDecisionConsumerTest {
    private HttpServer server;
    private JdbcTemplate jdbc;
    private CreditDecisionConsumer consumer;
    private final AtomicInteger forwarded = new AtomicInteger();

    @BeforeEach void setUp() throws Exception {
        jdbc = new JdbcTemplate(new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", ""));
        jdbc.execute("CREATE TABLE credit_notification_delivery(event_id UUID PRIMARY KEY,reference VARCHAR(40),subject VARCHAR(160),decision VARCHAR(16),message VARCHAR(200),received_at TIMESTAMP WITH TIME ZONE)");
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/events", exchange -> {
            byte[] body = exchange.getRequestBody().readAllBytes();
            if ("test-token".equals(exchange.getRequestHeaders().getFirst("X-Ebank-Event-Token"))
                    && new String(body, StandardCharsets.UTF_8).contains("CreditApproved")) forwarded.incrementAndGet();
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
        });
        server.start();
        consumer = new CreditDecisionConsumer(jdbc, "http://127.0.0.1:" + server.getAddress().getPort() + "/events", "test-token", RestClient.create());
    }

    @AfterEach void tearDown() { server.stop(0); }

    @Test void shouldForwardDecisionOnlyOnceAfterDuplicateKafkaDelivery() {
        String payload = UUID.randomUUID() + "|CR-123|client-1|DECIDED|ACCEPTED|ANGULAR";
        ConsumerRecord<String, String> record = new ConsumerRecord<>("ebank.credit.events", 0, 1, "CR-123", payload);
        consumer.consume(record);
        consumer.consume(record);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_notification_delivery", Long.class)).isEqualTo(1);
        assertThat(forwarded.get()).isEqualTo(1);
    }

    @Test void shouldIgnoreCreatedEvent() {
        consumer.consume(new ConsumerRecord<>("ebank.credit.events", 0, 1, "CR-123",
                UUID.randomUUID() + "|CR-123|client-1|CREATED|PENDING|TELEGRAM"));
        assertThat(forwarded.get()).isZero();
    }

    @Test void shouldRejectMismatchedKafkaKey() {
        assertThatThrownBy(() -> consumer.consume(new ConsumerRecord<>("ebank.credit.events", 0, 1, "CR-other",
                UUID.randomUUID() + "|CR-123|client-1|DECIDED|ACCEPTED|ANGULAR")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(forwarded.get()).isZero();
    }
}
