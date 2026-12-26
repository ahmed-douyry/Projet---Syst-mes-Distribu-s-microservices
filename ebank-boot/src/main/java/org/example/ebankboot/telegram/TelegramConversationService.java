package org.example.ebankboot.telegram;

import org.example.ebankboot.agents.EbankAIAgent;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
public class TelegramConversationService {
    private static final Logger log = LoggerFactory.getLogger(TelegramConversationService.class);
    private final JdbcTemplate jdbc;
    private final TelegramLinkService links;
    private final EbankAIAgent agent;
    private final PersonalAccountLookup personalAccounts;
    private final CustomerSelfService selfService;
    private final ObjectProvider<TelegramBot> bot;
    private final ConcurrentHashMap<String, CopyOnWriteArrayList<SseEmitter>> listeners = new ConcurrentHashMap<>();

    public TelegramConversationService(JdbcTemplate jdbc, TelegramLinkService links, EbankAIAgent agent, PersonalAccountLookup personalAccounts,
            CustomerSelfService selfService, ObjectProvider<TelegramBot> bot) {
        this.jdbc = jdbc; this.links = links; this.agent = agent; this.personalAccounts = personalAccounts; this.selfService = selfService; this.bot = bot;
    }

    public List<Message> history(String subject, Instant before) {
        long telegramId = requireLink(subject).telegramId();
        String sql = "SELECT id,source,sender,content,status,created_at FROM telegram_message WHERE subject=? AND telegram_id=? AND created_at<? ORDER BY created_at DESC,id DESC LIMIT 30";
        return jdbc.query(sql, (rs, row) -> new Message(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getObject(6, OffsetDateTime.class).toInstant()),
                subject, telegramId, OffsetDateTime.ofInstant(before == null ? Instant.now().plusSeconds(1) : before, ZoneOffset.UTC)).reversed();
    }

    public boolean personalAccountQuestion(String content) {
        return content != null && personalAccounts.isPersonalAccountsQuestion(content);
    }

    public Message webMessage(String subject, String content, UUID correlationId) {
        return webMessage(subject, content, correlationId, null);
    }

    public Message webMessage(String subject, String content, UUID correlationId, org.springframework.security.oauth2.jwt.Jwt jwt) {
        TelegramLinkService.Link link = requireLink(subject);
        String clean = validate(content);
        Message incoming = save(link, "WEB", "USER", clean, null, correlationId, "PROCESSING");
        if (incoming == null) return existing(correlationId);
        try {
            publish(subject, "typing", "true");
            boolean personalQuestion = personalAccounts.isPersonalAccountsQuestion(clean);
            String response = personalQuestion
                    ? jwt == null || !subject.equals(jwt.getSubject()) ? "Accès aux comptes refusé." : personalAccounts.answerAuthenticated(jwt)
                    : selfService.answer(subject, clean).orElseGet(() -> agent.chat(clean, conversationKey(link)));
            Message answer = save(link, "WEB", "ASSISTANT", response, null, null, "SENT");
            updateStatus(incoming.id(), "SENT");
            relayToTelegram(link, clean, response);
            return answer;
        } catch (RuntimeException ex) {
            updateStatus(incoming.id(), "FAILED");
            throw ex;
        } finally { publish(subject, "typing", "false"); }
    }

    public String telegramMessage(long telegramId, long updateId, String content) {
        TelegramLinkService.Link link = links.findByTelegramId(telegramId).orElse(null);
        if (link == null) return "Associez d’abord ce compte Telegram depuis eBank.";
        String clean = validate(content);
        Message incoming = save(link, "TELEGRAM", "USER", clean, updateId, null, "PROCESSING");
        if (incoming == null) return null;
        try {
            publish(link.subject(), "typing", "true");
            String response = personalAccounts.isPersonalAccountsQuestion(clean)
                    ? telegramPersonalAccounts(link)
                    : selfService.answer(link.subject(), clean).orElseGet(() -> agent.chat(clean, conversationKey(link)));
            save(link, "TELEGRAM", "ASSISTANT", response, null, null, "SENT");
            updateStatus(incoming.id(), "SENT");
            return response;
        } catch (RuntimeException ex) {
            updateStatus(incoming.id(), "FAILED");
            throw ex;
        } finally { publish(link.subject(), "typing", "false"); }
    }

    public SseEmitter stream(String subject) {
        requireLink(subject);
        SseEmitter emitter = new SseEmitter(0L);
        listeners.computeIfAbsent(subject, ignored -> new CopyOnWriteArrayList<>()).add(emitter);
        emitter.onCompletion(() -> listeners.getOrDefault(subject, new CopyOnWriteArrayList<>()).remove(emitter));
        emitter.onError(error -> listeners.getOrDefault(subject, new CopyOnWriteArrayList<>()).remove(emitter));
        return emitter;
    }

    public void close(String subject) {
        listeners.getOrDefault(subject, new CopyOnWriteArrayList<>()).forEach(SseEmitter::complete);
        listeners.remove(subject);
    }

    private TelegramLinkService.Link requireLink(String subject) {
        return links.findBySubject(subject).orElseThrow(() -> new IllegalStateException("Compte Telegram non associé"));
    }

    private String conversationKey(TelegramLinkService.Link link) { return "telegram:" + link.subject() + ":" + link.telegramId() + ":" + link.linkedAt().toEpochMilli(); }

    private String telegramPersonalAccounts(TelegramLinkService.Link link) {
        return "Pour consulter vos comptes et soldes, connectez-vous à eBank. Telegram ne dispose pas de votre session bancaire sécurisée.";
    }

    private void relayToTelegram(TelegramLinkService.Link link, String question, String answer) {
        if (links.findBySubject(link.subject()).filter(current -> current.telegramId() == link.telegramId()
                && current.linkedAt().equals(link.linkedAt())).isEmpty()) return;
        try {
            sendChunks(link.telegramId(), "Vous (web) : ", question);
            sendChunks(link.telegramId(), "Assistant (web) : ", answer);
        } catch (Exception ex) {
            log.warn("Impossible de transmettre la conversation web au compte Telegram associé", ex);
        }
    }

    private void sendChunks(long telegramId, String prefix, String content) throws org.telegram.telegrambots.meta.exceptions.TelegramApiException {
        for (int start = 0; start < content.length(); start += 3500) {
            bot.getObject().sendAlert(telegramId, prefix + content.substring(start, Math.min(content.length(), start + 3500)));
        }
    }

    private String validate(String content) {
        if (content == null || content.isBlank() || content.length() > 4000) throw new IllegalArgumentException("Message vide ou trop long");
        if (content.matches("(?is).*(?:\\b(?:otp|pin|cvv|mot de passe|password)\\b\\s*[:=]\\s*\\S+).*"))
            throw new IllegalArgumentException("Ne transmettez pas de code ou de secret bancaire");
        return content.trim();
    }

    private Message save(TelegramLinkService.Link link, String source, String sender, String content, Long updateId, UUID correlation, String status) {
        UUID id = UUID.randomUUID();
        Instant now = Instant.now();
        try {
            jdbc.update("INSERT INTO telegram_message(id,subject,telegram_id,source,sender,content,telegram_update_id,correlation_id,status,created_at) VALUES(?,?,?,?,?,?,?,?,?,?)",
                    id, link.subject(), link.telegramId(), source, sender, content, updateId, correlation, status, OffsetDateTime.ofInstant(now, ZoneOffset.UTC));
        } catch (org.springframework.dao.DuplicateKeyException duplicate) { return null; }
        Message message = new Message(id, source, sender, content, status, now);
        publish(link.subject(), "message", message);
        return message;
    }

    private Message existing(UUID correlation) {
        return jdbc.query("SELECT id,source,sender,content,status,created_at FROM telegram_message WHERE correlation_id=?",
                (rs, row) -> new Message(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5), rs.getObject(6, OffsetDateTime.class).toInstant()), correlation).getFirst();
    }

    private void updateStatus(UUID id, String status) {
        jdbc.update("UPDATE telegram_message SET status=? WHERE id=?", status, id);
        jdbc.query("SELECT subject,source,sender,content,created_at FROM telegram_message WHERE id=?",
                rs -> {
                    publish(rs.getString(1), "message", new Message(id, rs.getString(2), rs.getString(3),
                            rs.getString(4), status, rs.getObject(5, OffsetDateTime.class).toInstant()));
                }, id);
    }

    private void publish(String subject, String event, Object data) {
        listeners.getOrDefault(subject, new CopyOnWriteArrayList<>()).removeIf(emitter -> {
            try { emitter.send(SseEmitter.event().name(event).data(data)); return false; }
            catch (Exception ex) { emitter.complete(); return true; }
        });
    }

    public record Message(UUID id, String source, String sender, String content, String status, Instant createdAt) { }
}
