package org.example.ebankboot.credit;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.example.ebankboot.notification.NotificationService;

import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Component
public class CreditKafkaOutbox {
    private final JdbcTemplate jdbc;
    private final KafkaTemplate<String, String> kafka;
    @Value("${ebank.kafka.enabled:false}") private boolean enabled;
    @Value("${ebank.kafka.credit-topic:ebank.credit.events}") private String topic;

    public CreditKafkaOutbox(JdbcTemplate jdbc, KafkaTemplate<String, String> kafka) {
        this.jdbc = jdbc; this.kafka = kafka;
    }

    public boolean enabled() { return enabled; }

    public void enqueue(String reference, String subject, String type, String status, String channel) {
        UUID id = UUID.nameUUIDFromBytes((subject + ":" + reference + ":" + status).getBytes(StandardCharsets.UTF_8));
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        jdbc.update("INSERT INTO credit_kafka_outbox(id,reference,subject,event_type,status,channel,created_at,next_attempt_at) VALUES(?,?,?,?,?,?,?,?)",
                id, reference, subject, type, status, channel, now, now);
    }

    @Scheduled(fixedDelayString = "${ebank.kafka.outbox-poll-ms:3000}")
    @Transactional
    public void dispatch() {
        if (!enabled) return;
        List<Event> due = jdbc.query("SELECT id,reference,subject,event_type,status,channel,attempts FROM credit_kafka_outbox WHERE published_at IS NULL AND next_attempt_at<=? AND attempts<12 ORDER BY created_at LIMIT 50",
                this::map, OffsetDateTime.now(ZoneOffset.UTC));
        for (Event event : due) {
            try {
                kafka.send(topic, event.reference(), event.encode()).get(10, TimeUnit.SECONDS);
                jdbc.update("UPDATE credit_kafka_outbox SET published_at=? WHERE id=? AND published_at IS NULL", OffsetDateTime.now(ZoneOffset.UTC), event.id());
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                retry(event);
                return;
            } catch (Exception failed) {
                retry(event);
            }
        }
    }

    private void retry(Event event) {
        long backoff = Math.min(300, 1L << Math.min(event.attempts(), 8));
        jdbc.update("UPDATE credit_kafka_outbox SET attempts=attempts+1,next_attempt_at=? WHERE id=? AND published_at IS NULL",
                OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(backoff), event.id());
    }

    private Event map(ResultSet rs, int row) throws SQLException {
        return new Event(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getString(6), rs.getInt(7));
    }

    public record Event(UUID id, String reference, String subject, String type, String status, String channel, int attempts) {
        String encode() { return id + "|" + reference + "|" + subject + "|" + type + "|" + status + "|" + channel; }
        static Event decode(String payload) {
            String[] fields = payload.split("\\|", -1);
            if (fields.length != 6 || !fields[1].startsWith("CR-") || fields[2].isBlank()
                    || !List.of("CREATED", "DECIDED").contains(fields[3])
                    || !List.of("PENDING", "ACCEPTED", "REJECTED").contains(fields[4]))
                throw new IllegalArgumentException("Invalid credit event");
            return new Event(UUID.fromString(fields[0]), fields[1], fields[2], fields[3], fields[4], fields[5], 0);
        }
    }
}

@Component
@ConditionalOnProperty(name = "ebank.kafka.enabled", havingValue = "true")
@ConditionalOnProperty(name = "ebank.kafka.notification-consumer.enabled", havingValue = "true", matchIfMissing = true)
class CreditDecisionNotificationConsumer {
    private final NotificationService notifications;
    CreditDecisionNotificationConsumer(NotificationService notifications) { this.notifications = notifications; }

    @KafkaListener(topics = "${ebank.kafka.credit-topic:ebank.credit.events}", groupId = "ebank-credit-notifications")
    public void consume(ConsumerRecord<String, String> record) {
        CreditKafkaOutbox.Event event = CreditKafkaOutbox.Event.decode(record.value());
        if (!record.key().equals(event.reference())) throw new IllegalArgumentException("Credit event key mismatch");
        if ("DECIDED".equals(event.type())) notifications.decision(event.subject(), event.reference(), event.status());
    }
}

@Configuration
@ConditionalOnProperty(name = "ebank.kafka.enabled", havingValue = "true")
class CreditKafkaTopicConfiguration {
    @Bean NewTopic creditEventsTopic(@Value("${ebank.kafka.credit-topic:ebank.credit.events}") String name) {
        return TopicBuilder.name(name).partitions(3).replicas(1).build();
    }
}
