package com.example.ebankbot.telegram;

import com.example.ebankbot.agents.EbankAiAgent;
import com.example.ebankbot.credit.CreditConversation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.interfaces.LongPollingUpdateConsumer;
import org.telegram.telegrambots.longpolling.starter.SpringLongPollingBot;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.message.Message;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

/**
 * Bot Telegram. Les commandes de crédit (/lier, /credit, /mesdemandes, /annuler) et les étapes d'une
 * demande en cours (montant, durée, OUI) sont traitées par {@link CreditConversation}, sans LLM.
 * Les autres messages vont à l'agent IA ebank, et sa réponse est renvoyée dans la même conversation.
 * Le bot n'est créé que si telegram.bot.token a une valeur (voir secrets.properties).
 */
@Component
@ConditionalOnExpression("'${telegram.bot.token:}' != ''")
public class TelegramBot implements SpringLongPollingBot, LongPollingSingleThreadUpdateConsumer {

    private static final Logger log = LoggerFactory.getLogger(TelegramBot.class);

    private final EbankAiAgent ebankAiAgent;
    private final CreditConversation creditConversation;
    private final String botToken;
    private final TelegramClient telegramClient;

    public TelegramBot(EbankAiAgent ebankAiAgent, CreditConversation creditConversation,
                       @Value("${telegram.bot.token}") String botToken) {
        this.ebankAiAgent = ebankAiAgent;
        this.creditConversation = creditConversation;
        this.botToken = botToken;
        this.telegramClient = new OkHttpTelegramClient(botToken);
    }

    @Override
    public String getBotToken() {
        return botToken;
    }

    @Override
    public LongPollingUpdateConsumer getUpdatesConsumer() {
        return this;
    }

    @Override
    public void consume(Update update) {
        if (!update.hasMessage() || !update.getMessage().hasText()) return;

        Message message = update.getMessage();
        // l'id du chat vient de Telegram ; il sert de clé au lien E-Bank et à la mémoire de conversation
        String chatId = message.getChatId().toString();

        String response;
        try {
            response = creditConversation.handle(chatId, message.getText())
                    .orElseGet(() -> ebankAiAgent.chatTelegram(message.getText(), chatId));
        } catch (Exception e) {
            log.error("Erreur de l'agent IA", e);
            response = "Désolé, une erreur est survenue. Réessayez dans un instant.";
        }

        // Telegram limite un message à 4096 caractères
        if (response.length() > 4000) response = response.substring(0, 4000);

        try {
            telegramClient.execute(SendMessage.builder().chatId(chatId).text(response).build());
        } catch (TelegramApiException e) {
            log.error("Impossible d'envoyer la réponse Telegram", e);
        }
    }
}
