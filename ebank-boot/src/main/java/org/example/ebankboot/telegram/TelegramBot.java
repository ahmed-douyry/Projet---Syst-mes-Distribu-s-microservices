package org.example.ebankboot.telegram;

import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.TelegramBotsApi;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.updatesreceivers.DefaultBotSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;


@Component
@ConditionalOnProperty(name = "telegram.enabled", havingValue = "true", matchIfMissing = true)
public class TelegramBot extends TelegramLongPollingBot {
    private static final Logger log = LoggerFactory.getLogger(TelegramBot.class);
    @Value("${telegram.token}")
    private String telegramBotToken;
    @Value("${telegram.username:EbankAIAgent2026Bot}")
    private String telegramBotUsername;
    private final TelegramLinkService telegramLinkService;
    private final TelegramConversationService conversations;
    private final org.springframework.beans.factory.ObjectProvider<TelegramCreditCommands> commands;

    public TelegramBot(TelegramLinkService telegramLinkService, TelegramConversationService conversations, org.springframework.beans.factory.ObjectProvider<TelegramCreditCommands> commands) {
        this.telegramLinkService = telegramLinkService;
        this.conversations = conversations;
        this.commands = commands;
    }

    @PostConstruct
    public void registerTelegramBot() {
        try {
            TelegramBotsApi api = new TelegramBotsApi(DefaultBotSession.class);
            api.registerBot(this);
        } catch (TelegramApiException e) {
            throw new RuntimeException(e);
        }
    }

    @Override
    public void onUpdateReceived(Update telegraRequest) {
        try {
            if (!telegraRequest.hasMessage()) return;
            String messageText = telegraRequest.getMessage().getText();
            Long chatId = telegraRequest.getMessage().getChatId();
            if (telegraRequest.getMessage().getFrom() == null ||
                    !chatId.equals(telegraRequest.getMessage().getFrom().getId())) return;
            if (messageText != null && messageText.startsWith("/start")) {
                String[] startParts = messageText.trim().split("\\s+", 2);
                if (startParts.length == 2) {
                    handleLinkCommand(telegraRequest, "/link " + startParts[1], chatId);
                } else {
                    sendTextMessage(chatId, "Bienvenue sur le bot eBank. Générez un code dans votre espace eBank, puis envoyez /link suivi du code ou scannez le QR code affiché.");
                }
                return;
            }
            if (messageText != null && (messageText.equals("/link") || messageText.startsWith("/link "))) {
                handleLinkCommand(telegraRequest, messageText, chatId);
                return;
            }
            if (messageText == null || !telegraRequest.getMessage().isUserMessage()) return;
            var command = commands.getObject().handle(chatId, telegraRequest.getUpdateId(), messageText);
            if (command.isPresent()) { sendTextMessage(chatId, command.get()); return; }
            String answer = conversations.telegramMessage(chatId, telegraRequest.getUpdateId(), messageText);
            if (answer != null) sendTextMessage(chatId, answer);

        } catch (Exception e) {
            log.error("Impossible de traiter le message Telegram", e);
            if (telegraRequest.hasMessage() && telegraRequest.getMessage().getChatId() != null) {
                try {
                    sendTextMessage(telegraRequest.getMessage().getChatId(),
                            "Je n’ai pas pu traiter votre demande. Réessayez dans un instant.");
                } catch (TelegramApiException sendError) {
                    log.error("Impossible d’envoyer le message d’erreur Telegram", sendError);
                }
            }
        }
    }

    private void handleLinkCommand(Update update, String text, Long chatId) throws TelegramApiException {
        String[] parts = text.trim().split("\\s+");
        if (parts.length != 2 || update.getMessage().getFrom() == null) {
            sendTextMessage(chatId, "Format attendu : /link CODE. Générez d’abord un code depuis votre espace eBank.");
            return;
        }
        String username = update.getMessage().getFrom().getUserName();
        TelegramLinkService.LinkResult result = telegramLinkService.link(
                parts[1], update.getMessage().getFrom().getId(), username,
                update.getMessage().getFrom().getFirstName(), update.getMessage().getFrom().getLastName());
        sendTextMessage(chatId, result.message());
    }

    @Override
    public String getBotUsername() {
        return telegramBotUsername;
    }

    @Override
    public String getBotToken() {
        return telegramBotToken;
    }

    public void sendAlert(long chatId, String text) throws TelegramApiException { sendTextMessage(chatId, text); }

    private void sendTextMessage(long chatId, String text) throws TelegramApiException {
        SendMessage sendMessage = new SendMessage(String.valueOf(chatId), text);
        execute(sendMessage);
    }

}
