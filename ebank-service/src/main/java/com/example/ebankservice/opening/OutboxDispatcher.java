package com.example.ebankservice.opening;
import org.springframework.beans.factory.annotation.Value;import org.springframework.scheduling.annotation.Scheduled;import org.springframework.stereotype.Component;import org.springframework.transaction.annotation.Transactional;import org.springframework.web.client.RestClient;import java.time.Instant;import java.util.Map;
@Component public class OutboxDispatcher {
 private final OutboxEventRepository repo;private final RestClient http=RestClient.create();
 @Value("${ebank.events.url:http://ebank-boot:8082/api/internal/events}") String url;@Value("${ebank.events.token:}") String token;
 public OutboxDispatcher(OutboxEventRepository r){repo=r;}
 @Scheduled(fixedDelayString="${ebank.events.poll-ms:3000}") @Transactional public void dispatch(){if(token.isBlank())return;for(OutboxEvent e:repo.findDue(Instant.now()))try{http.post().uri(url).header("X-Ebank-Event-Token",token).body(Map.of("id",e.getId().toString(),"eventType",e.getEventType(),"aggregateId",e.getAggregateId(),"subject",e.getSubject())).retrieve().toBodilessEntity();e.published();}catch(Exception ex){e.failed(ex.getMessage());}}
}
