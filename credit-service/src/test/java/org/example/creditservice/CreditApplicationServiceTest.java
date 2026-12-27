package org.example.creditservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;

class CreditApplicationServiceTest {
    private JdbcTemplate jdbc;
    private CreditApplicationService credits;

    @BeforeEach void setUp() {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "");
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("CREATE TABLE credit_application(reference VARCHAR(40) PRIMARY KEY,subject VARCHAR(160),amount DECIMAL(19,2),duration_months INT,status VARCHAR(16),channel VARCHAR(16),created_at TIMESTAMP WITH TIME ZONE,decided_at TIMESTAMP WITH TIME ZONE,decision_reason VARCHAR(1000),telegram_update_id BIGINT UNIQUE)");
        jdbc.execute("CREATE TABLE credit_kafka_outbox(id UUID PRIMARY KEY,reference VARCHAR(40),subject VARCHAR(160),event_type VARCHAR(16),status VARCHAR(16),channel VARCHAR(16),created_at TIMESTAMP WITH TIME ZONE,published_at TIMESTAMP WITH TIME ZONE,attempts INT DEFAULT 0,next_attempt_at TIMESTAMP WITH TIME ZONE)");
        var policy = new CreditPolicy(new BigDecimal("5000"), new BigDecimal("500000"), 12, 84, "4.5", "MAD");
        var events = new CreditKafkaOutbox(jdbc, mock(KafkaTemplate.class));
        credits = new CreditApplicationService(jdbc, policy, events, new TransactionTemplate(new DataSourceTransactionManager(dataSource)));
    }

    @Test void shouldCreateCreditAndPersistOutboxEvent() {
        var created = credits.create("client-1", new BigDecimal("10000"), 24);
        assertThat(created.status()).isEqualTo("PENDING");
        assertThat(created.channel()).isEqualTo("ANGULAR");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_kafka_outbox", Long.class)).isEqualTo(1);
    }

    @Test void shouldMakeTelegramUpdateIdempotent() {
        var first = credits.createTelegram("client-1", new BigDecimal("10000"), 24, 7L);
        var repeated = credits.createTelegram("client-1", new BigDecimal("10000"), 24, 7L);
        assertThat(repeated.reference()).isEqualTo(first.reference());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_application", Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_kafka_outbox", Long.class)).isEqualTo(1);
    }

    @Test void shouldDecideOnceWithRequiredReason() {
        var created = credits.create("client-1", new BigDecimal("10000"), 24);
        assertThatThrownBy(() -> credits.decide(created.reference(), "REJECTED", " ")).isInstanceOf(IllegalArgumentException.class);
        var decision = credits.decide(created.reference(), "REJECTED", "Motif du refus");
        assertThat(decision.status()).isEqualTo("REJECTED");
        credits.decide(created.reference(), "REJECTED", "Motif du refus");
        assertThatThrownBy(() -> credits.decide(created.reference(), "ACCEPTED", "Autre motif"))
                .isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_kafka_outbox", Long.class)).isEqualTo(2);
    }

    @Test void shouldIsolateClients() {
        var created = credits.create("client-1", new BigDecimal("10000"), 24);
        assertThat(credits.mine("client-2")).isEmpty();
        assertThatThrownBy(() -> credits.mineByReference("client-2", created.reference())).isInstanceOf(IllegalArgumentException.class);
    }
}
