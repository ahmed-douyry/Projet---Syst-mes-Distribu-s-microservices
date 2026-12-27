package org.example.creditnotifications;

import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.backoff.ExponentialBackOff;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;

@Service
public class CreditDecisionConsumer {
    private final JdbcTemplate jdbc;
    private final RestClient bridge;
    private final String bridgeUrl;
    private final String token;

    @Autowired
    public CreditDecisionConsumer(JdbcTemplate jdbc,
            @Value("${eb.reply.url}") String bridgeUrl,
            @Value("${eb.reply.token}") String token) {
        this(jdbc, bridgeUrl, token, defaultClient());
    }

    CreditDecisionConsumer(JdbcTemplate jdbc, String bridgeUrl, String token, RestClient bridge) {
        this.jdbc = jdbc;
        this.bridgeUrl = bridgeUrl;
        this.token = token;
        this.bridge = bridge;
    }

    private static RestClient defaultClient() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(5000);
        return RestClient.builder().requestFactory(factory).build();
    }

    @KafkaListener(topics = "${ebank.kafka.credit-topic:ebank.credit.events}", groupId = "ebank-credit-notification-service")
    @Transactional
    public void consume(ConsumerRecord<String, String> record) {
        Event event = Event.parse(record.value());
        if (!event.reference().equals(record.key())) throw new IllegalArgumentException("Credit event key mismatch");
        if (!"DECIDED".equals(event.type())) return;
        if (token.isBlank()) throw new IllegalStateException("Internal events token is missing");
        Long existing = jdbc.queryForObject("SELECT COUNT(*) FROM credit_notification_delivery WHERE event_id=?", Long.class, event.id());
        if (existing != null && existing > 0) return;
        jdbc.update("INSERT INTO credit_notification_delivery(event_id,reference,subject,decision,message,received_at) VALUES(?,?,?,?,?,?)",
                event.id(), event.reference(), event.subject(), event.status(),
                "ACCEPTED".equals(event.status()) ? "Votre demande de crédit a été acceptée." : "Votre demande de crédit a été refusée.",
                OffsetDateTime.now(ZoneOffset.UTC));
        bridge.post().uri(bridgeUrl).header("X-Ebank-Event-Token", token)
                .body(new InternalEvent(event.id().toString(),
                        "ACCEPTED".equals(event.status()) ? "CreditApproved" : "CreditRejected",
                        event.reference(), event.subject()))
                .retrieve().toBodilessEntity();
    }

    public record InternalEvent(String id, String eventType, String aggregateId, String subject) { }
    record Event(UUID id, String reference, String subject, String type, String status) {
        static Event parse(String payload) {
            if (payload == null || payload.length() > 1024) throw new IllegalArgumentException("Invalid credit event");
            String[] parts = payload.split("\\|", -1);
            if (parts.length != 6 || parts[1].length() > 40 || !parts[1].startsWith("CR-")
                    || parts[2].isBlank() || parts[2].length() > 160
                    || !List.of("CREATED", "DECIDED").contains(parts[3])
                    || !List.of("PENDING", "ACCEPTED", "REJECTED").contains(parts[4])
                    || !List.of("ANGULAR", "TELEGRAM").contains(parts[5])
                    || ("CREATED".equals(parts[3]) && !"PENDING".equals(parts[4]))
                    || ("DECIDED".equals(parts[3]) && "PENDING".equals(parts[4])))
                throw new IllegalArgumentException("Invalid credit event");
            return new Event(UUID.fromString(parts[0]), parts[1], parts[2], parts[3], parts[4]);
        }
    }
}

@Configuration
class CreditConsumerRetryConfiguration {
    private static final Logger log = LoggerFactory.getLogger(CreditConsumerRetryConfiguration.class);

    @Bean
    DefaultErrorHandler creditConsumerErrorHandler() {
        ExponentialBackOff backoff = new ExponentialBackOff(1000, 2);
        backoff.setMaxInterval(60000);
        backoff.setMaxElapsedTime(Long.MAX_VALUE);
        DefaultErrorHandler handler = new DefaultErrorHandler((record, error) ->
                log.warn("Discarded invalid credit event at offset {}", record.offset()), backoff);
        handler.addNotRetryableExceptions(IllegalArgumentException.class);
        return handler;
    }
}
