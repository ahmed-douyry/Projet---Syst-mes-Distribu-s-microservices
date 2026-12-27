package org.example.creditservice;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
class CreditPostgresIntegrationTest {
    @Container static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");
    private JdbcTemplate jdbc;
    private TransactionTemplate transactions;
    private CreditApplicationService credits;
    private CreditPolicy policy;

    @BeforeEach void setUp() {
        var dataSource = new DriverManagerDataSource(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        Flyway.configure().dataSource(dataSource).load().migrate();
        jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("TRUNCATE credit_kafka_outbox, credit_application");
        transactions = new TransactionTemplate(new DataSourceTransactionManager(dataSource));
        policy = new CreditPolicy(new BigDecimal("5000"), new BigDecimal("500000"), 12, 84, "4.5", "MAD");
        credits = new CreditApplicationService(jdbc, policy, new CreditKafkaOutbox(jdbc, mock(KafkaTemplate.class)), transactions);
    }

    @Test void shouldKeepOneTelegramRequestUnderConcurrentDelivery() throws Exception {
        long updateId = Math.abs(UUID.randomUUID().getMostSignificantBits());
        var start = new CountDownLatch(1);
        Callable<CreditApplication> create = () -> {
            start.await();
            return credits.createTelegram("client-1", new BigDecimal("10000"), 24, updateId);
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(create);
            var second = pool.submit(create);
            start.countDown();
            assertThat(first.get().reference()).isEqualTo(second.get().reference());
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_application", Long.class)).isEqualTo(1);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_kafka_outbox", Long.class)).isEqualTo(1);
    }

    @Test void shouldRollbackCreditWhenOutboxInsertFails() {
        var failing = mock(CreditKafkaOutbox.class);
        doThrow(new IllegalStateException("outbox unavailable")).when(failing)
                .enqueue(any(), any(), any(), any(), any());
        var service = new CreditApplicationService(jdbc, policy, failing, transactions);
        assertThatThrownBy(() -> transactions.execute(status -> service.create("client-1", new BigDecimal("10000"), 24)))
                .isInstanceOf(IllegalStateException.class);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM credit_application", Long.class)).isZero();
    }
}
