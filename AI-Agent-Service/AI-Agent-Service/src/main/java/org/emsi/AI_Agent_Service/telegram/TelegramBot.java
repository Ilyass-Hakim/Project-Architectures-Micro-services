package org.emsi.AI_Agent_Service.telegram;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.emsi.AI_Agent_Service.agents.EbankAiAgent;
import org.emsi.AI_Agent_Service.credit.CreditMcpClient;
import org.emsi.AI_Agent_Service.credit.CreditRequestView;
import org.emsi.AI_Agent_Service.credit.CreditToolException;
import org.emsi.AI_Agent_Service.credit.PendingCreditRequests;
import org.emsi.AI_Agent_Service.credit.PendingCreditRequests.Draft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendChatAction;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageReplyMarkup;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import org.telegram.telegrambots.meta.generics.TelegramClient;

@Component
@ConditionalOnProperty(prefix = "telegram.bot", name = "token")
public class TelegramBot implements LongPollingSingleThreadUpdateConsumer, DisposableBean {

    static final int MAX_MESSAGE_LENGTH = 4096;

    static final String WELCOME = """
            Bonjour ! Je suis l'assistant de la banque EBank.
            Pour déposer et suivre vos demandes de crédit, liez d'abord ce compte Telegram :
            générez un code dans votre espace E-Bank (section Telegram), puis envoyez /lier CODE.
            Exemples :
            - Je voudrais un crédit de 80000 MAD sur 36 mois
            - Où en sont mes demandes de crédit ?
            - Quels sont les comptes de Imane ?""";

    static final String LINK_USAGE = "Envoyez /lier suivi du code affiché dans votre espace E-Bank, par exemple : /lier K7P2QX";
    static final String LINKED = "Votre compte Telegram est maintenant lié à votre espace E-Bank. Vous pouvez déposer et suivre vos demandes de crédit ici.";
    static final String INVALID_CODE = "Ce code est invalide ou a expiré. Générez-en un nouveau dans votre espace E-Bank.";
    static final String EXPIRED = "Cette demande a expiré ou a déjà été traitée : aucune demande n'a été créée.";
    static final String CANCELLED = "Demande annulée : aucune demande n'a été créée.";
    static final String CONFIRM_PREFIX = "credit:confirm:";
    static final String CANCEL_PREFIX = "credit:cancel:";

    static final String ERROR = "Désolé, je n'ai pas pu traiter ta demande. Réessaie dans un instant.";

    private static final Logger log = LoggerFactory.getLogger(TelegramBot.class);

    static final int MAX_START_ATTEMPTS = 30;
    static final long RETRY_DELAY_SECONDS = 10;
    static final long MAX_RETRY_DELAY_SECONDS = 60;

    private final EbankAiAgent agent;
    private final CreditMcpClient creditClient;
    private final PendingCreditRequests pending;
    private final String token;
    private final TelegramClient telegramClient;
    private volatile TelegramBotsLongPollingApplication botsApplication;
    private volatile boolean stopped;

    @Autowired
    public TelegramBot(EbankAiAgent agent, CreditMcpClient creditClient, PendingCreditRequests pending,
                       @Value("${telegram.bot.token}") String token) {
        this(agent, creditClient, pending, token, new OkHttpTelegramClient(token));
    }

    TelegramBot(EbankAiAgent agent, CreditMcpClient creditClient, PendingCreditRequests pending, String token,
                TelegramClient telegramClient) {
        this.agent = agent;
        this.creditClient = creditClient;
        this.pending = pending;
        this.token = token;
        this.telegramClient = telegramClient;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        Thread.ofVirtual().name("telegram-bot-start").start(this::connectWithRetry);
    }

    private void connectWithRetry() {
        for (int attempt = 1; attempt <= MAX_START_ATTEMPTS && !stopped; attempt++) {
            TelegramBotsLongPollingApplication application = new TelegramBotsLongPollingApplication();
            try {
                application.registerBot(token, this);
                botsApplication = application;
                log.info("Telegram bot started (long polling)");
                return;
            }
            catch (TelegramApiException e) {
                closeQuietly(application);
                if (attempt == MAX_START_ATTEMPTS) {
                    log.error("Telegram bot could not start, check TELEGRAM_BOT_TOKEN", e);
                    return;
                }
                long delaySeconds = Math.min(RETRY_DELAY_SECONDS * attempt, MAX_RETRY_DELAY_SECONDS);
                log.warn("Telegram bot start failed ({}), new attempt {}/{} in {} s",
                        e, attempt + 1, MAX_START_ATTEMPTS, delaySeconds);
                try {
                    Thread.sleep(delaySeconds * 1000);
                }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
        }
    }

    private static void closeQuietly(TelegramBotsLongPollingApplication application) {
        try {
            application.close();
        }
        catch (Exception e) {
            log.debug("Could not close Telegram application", e);
        }
    }

    @Override
    public void consume(Update update) {
        if (update.hasCallbackQuery()) {
            handleCallback(update.getCallbackQuery());
            return;
        }
        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }
        String chatId = update.getMessage().getChatId().toString();
        String text = update.getMessage().getText();
        sendTyping(chatId);
        String draftBefore = pending.current(chatId).map(Draft::id).orElse(null);
        for (String part : split(reply(chatId, text))) {
            send(chatId, part);
        }
        pending.current(chatId)
                .filter(draft -> !draft.id().equals(draftBefore))
                .ifPresent(draft -> sendRecap(chatId, draft));
    }

    String reply(String chatId, String text) {
        String command = text.trim();
        if (command.startsWith("/start")) {
            return WELCOME;
        }
        if (command.startsWith("/lier") || command.startsWith("/link")) {
            return link(chatId, command);
        }
        try {
            return plainText(agent.chatFromTelegram(chatId, text));
        }
        catch (RuntimeException e) {
            log.error("Agent error for Telegram chat {}", chatId, e);
            return ERROR;
        }
    }

    String link(String chatId, String command) {
        String[] words = command.split("\\s+");
        if (words.length < 2) {
            return LINK_USAGE;
        }
        try {
            creditClient.link(chatId, words[1]);
            return LINKED;
        }
        catch (CreditToolException e) {
            return INVALID_CODE;
        }
        catch (RuntimeException e) {
            log.error("Link error for Telegram chat {}", chatId, e);
            return ERROR;
        }
    }

    String handleCallback(String chatId, String data) {
        if (data.startsWith(CANCEL_PREFIX)) {
            pending.cancel(chatId, data.substring(CANCEL_PREFIX.length()));
            return CANCELLED;
        }
        if (!data.startsWith(CONFIRM_PREFIX)) {
            return EXPIRED;
        }
        Optional<Draft> draft = pending.take(chatId, data.substring(CONFIRM_PREFIX.length()));
        if (draft.isEmpty()) {
            return EXPIRED;
        }
        try {
            CreditRequestView created = creditClient.submit(chatId, draft.get().amount(), draft.get().durationMonths());
            return "Demande enregistrée. Référence : %s (statut : En attente). Vous la retrouverez aussi dans votre espace E-Bank."
                    .formatted(created.reference());
        }
        catch (RuntimeException e) {
            log.error("Credit submission failed for Telegram chat {}", chatId, e);
            return "La demande n'a pas pu être enregistrée. Réessayez dans un instant.";
        }
    }

    static String recapText(Draft draft) {
        return "Récapitulatif : crédit de %s MAD sur %d mois.\nConfirmez-vous le dépôt de cette demande ?"
                .formatted(formatAmount(draft.amount()), draft.durationMonths());
    }

    static InlineKeyboardMarkup recapButtons(Draft draft) {
        return InlineKeyboardMarkup.builder()
                .keyboardRow(new InlineKeyboardRow(
                        InlineKeyboardButton.builder().text("Confirmer").callbackData(CONFIRM_PREFIX + draft.id()).build(),
                        InlineKeyboardButton.builder().text("Annuler").callbackData(CANCEL_PREFIX + draft.id()).build()))
                .build();
    }

    static String formatAmount(BigDecimal amount) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.FRANCE);
        symbols.setGroupingSeparator(' ');
        return new DecimalFormat("#,##0.##", symbols).format(amount);
    }

    private void handleCallback(CallbackQuery callback) {
        String chatId = callback.getMessage().getChatId().toString();
        answer(callback.getId());
        removeButtons(chatId, callback.getMessage().getMessageId());
        send(chatId, handleCallback(chatId, callback.getData() == null ? "" : callback.getData()));
    }

    private void sendRecap(String chatId, Draft draft) {
        try {
            telegramClient.execute(SendMessage.builder().chatId(chatId).text(recapText(draft))
                    .replyMarkup(recapButtons(draft)).build());
        }
        catch (TelegramApiException e) {
            log.error("Could not send credit recap to Telegram chat {}", chatId, e);
        }
    }

    private void answer(String callbackId) {
        try {
            telegramClient.execute(AnswerCallbackQuery.builder().callbackQueryId(callbackId).build());
        }
        catch (TelegramApiException e) {
            log.warn("Could not answer Telegram callback {}", callbackId, e);
        }
    }

    private void removeButtons(String chatId, Integer messageId) {
        try {
            telegramClient.execute(EditMessageReplyMarkup.builder().chatId(chatId).messageId(messageId)
                    .replyMarkup(InlineKeyboardMarkup.builder().clearKeyboard().build()).build());
        }
        catch (TelegramApiException e) {
            log.debug("Could not remove buttons in Telegram chat {}", chatId, e);
        }
    }

    static String plainText(String text) {
        return text == null ? null : text.replace("**", "").replace("__", "");
    }

    static List<String> split(String text) {
        if (text == null || text.isBlank()) {
            return List.of(ERROR);
        }
        List<String> parts = new ArrayList<>();
        for (int start = 0; start < text.length(); start += MAX_MESSAGE_LENGTH) {
            parts.add(text.substring(start, Math.min(text.length(), start + MAX_MESSAGE_LENGTH)));
        }
        return parts;
    }

    private void sendTyping(String chatId) {
        try {
            SendChatAction typing = SendChatAction.builder().chatId(chatId).action("typing").build();
            telegramClient.execute(typing);
        }
        catch (TelegramApiException e) {
            log.warn("Could not send typing action to Telegram chat {}", chatId, e);
        }
    }

    private void send(String chatId, String text) {
        try {
            SendMessage message = SendMessage.builder().chatId(chatId).text(text).build();
            telegramClient.execute(message);
        }
        catch (TelegramApiException e) {
            log.error("Could not send message to Telegram chat {}", chatId, e);
        }
    }

    @Override
    public void destroy() throws Exception {
        stopped = true;
        if (botsApplication != null) {
            botsApplication.close();
        }
    }
}
