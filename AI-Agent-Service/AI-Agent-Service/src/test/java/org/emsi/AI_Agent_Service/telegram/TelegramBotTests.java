package org.emsi.AI_Agent_Service.telegram;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import org.emsi.AI_Agent_Service.agents.EbankAiAgent;
import org.emsi.AI_Agent_Service.credit.CreditMcpClient;
import org.emsi.AI_Agent_Service.credit.CreditRequestView;
import org.emsi.AI_Agent_Service.credit.CreditToolException;
import org.emsi.AI_Agent_Service.credit.PendingCreditRequests;
import org.emsi.AI_Agent_Service.credit.PendingCreditRequests.Draft;
import org.junit.jupiter.api.Test;
import org.telegram.telegrambots.meta.generics.TelegramClient;

class TelegramBotTests {

    private final EbankAiAgent agent = mock(EbankAiAgent.class);
    private final CreditMcpClient creditClient = mock(CreditMcpClient.class);
    private final PendingCreditRequests pending = new PendingCreditRequests(Duration.ofMinutes(10));
    private final TelegramBot bot = new TelegramBot(agent, creditClient, pending, "test-token", mock(TelegramClient.class));

    @Test
    void startCommandAnswersWithWelcomeMessage() {
        assertThat(bot.reply("42", "/start")).isEqualTo(TelegramBot.WELCOME);
        verifyNoInteractions(agent);
    }

    @Test
    void messageIsSentToAgentWithTheTelegramChatIdentity() {
        when(agent.chatFromTelegram("42", "Où en sont mes demandes ?")).thenReturn("Vous avez 1 demande en attente.");

        assertThat(bot.reply("42", "Où en sont mes demandes ?")).isEqualTo("Vous avez 1 demande en attente.");
    }

    @Test
    void markdownEmphasisIsRemovedForTelegram() {
        when(agent.chatFromTelegram("42", "Mes demandes ?")).thenReturn("Statut : **Acceptée**");

        assertThat(bot.reply("42", "Mes demandes ?")).isEqualTo("Statut : Acceptée");
    }

    @Test
    void agentErrorGivesAFriendlyMessage() {
        when(agent.chatFromTelegram(anyString(), anyString())).thenThrow(new RuntimeException("OpenAI unavailable"));

        assertThat(bot.reply("42", "Bonjour")).isEqualTo(TelegramBot.ERROR);
    }

    @Test
    void linkCommandLinksTheChatWithTheOneTimeCode() {
        assertThat(bot.reply("42", "/lier")).isEqualTo(TelegramBot.LINK_USAGE);
        assertThat(bot.reply("42", "/lier K7P2QX")).isEqualTo(TelegramBot.LINKED);
        verify(creditClient).link("42", "K7P2QX");

        doThrow(new CreditToolException("invalid")).when(creditClient).link("42", "BAD123");
        assertThat(bot.reply("42", "/lier BAD123")).isEqualTo(TelegramBot.INVALID_CODE);
        verifyNoInteractions(agent);
    }

    @Test
    void confirmedRecapCreatesExactlyOneRequest() {
        Draft draft = pending.prepare("42", new BigDecimal("80000"), 36);
        when(creditClient.submit("42", new BigDecimal("80000"), 36)).thenReturn(
                new CreditRequestView("CR-20261221-ABC123", new BigDecimal("80000"), 36, "TELEGRAM", "PENDING",
                        null, null, null));

        assertThat(TelegramBot.recapText(draft)).contains("80 000 MAD").contains("36 mois");
        assertThat(bot.handleCallback("42", TelegramBot.CONFIRM_PREFIX + draft.id())).contains("CR-20261221-ABC123");
        assertThat(bot.handleCallback("42", TelegramBot.CONFIRM_PREFIX + draft.id())).isEqualTo(TelegramBot.EXPIRED);
        verify(creditClient, times(1)).submit(anyString(), any(), anyInt());
    }

    @Test
    void cancelledOrInterruptedExchangeCreatesNothing() {
        Draft cancelled = pending.prepare("42", new BigDecimal("50000"), 24);
        assertThat(bot.handleCallback("42", TelegramBot.CANCEL_PREFIX + cancelled.id())).isEqualTo(TelegramBot.CANCELLED);
        assertThat(bot.handleCallback("42", TelegramBot.CONFIRM_PREFIX + cancelled.id())).isEqualTo(TelegramBot.EXPIRED);

        Draft otherChat = pending.prepare("43", new BigDecimal("50000"), 24);
        assertThat(bot.handleCallback("42", TelegramBot.CONFIRM_PREFIX + otherChat.id())).isEqualTo(TelegramBot.EXPIRED);

        Draft replaced = pending.prepare("44", new BigDecimal("50000"), 24);
        pending.prepare("44", new BigDecimal("60000"), 24);
        assertThat(bot.handleCallback("44", TelegramBot.CONFIRM_PREFIX + replaced.id())).isEqualTo(TelegramBot.EXPIRED);

        verify(creditClient, never()).submit(anyString(), any(), anyInt());
    }

    @Test
    void longAnswersAreSplitIntoTelegramMessages() {
        List<String> parts = TelegramBot.split("a".repeat(9000));

        assertThat(parts).hasSize(3);
        assertThat(parts.get(0)).hasSize(TelegramBot.MAX_MESSAGE_LENGTH);
        assertThat(String.join("", parts)).hasSize(9000);
    }
}
