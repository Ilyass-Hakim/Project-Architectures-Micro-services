package org.emsi.AI_Agent_Service.credit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

class CreditToolsTests {

    private final CreditMcpClient creditClient = mock(CreditMcpClient.class);
    private final PendingCreditRequests pending = new PendingCreditRequests(Duration.ofMinutes(10));
    private final CreditTools tools = new CreditTools(creditClient, pending);
    private final ToolContext telegram = new ToolContext(Map.of(CreditTools.CHAT_ID, "42"));

    @Test
    void preparesARecapWithoutSubmittingAnything() {
        when(creditClient.isLinked("42")).thenReturn(true);

        assertThat(tools.prepareCreditRequest(new BigDecimal("80000"), 36, telegram)).contains("Confirm");

        assertThat(pending.current("42")).hasValueSatisfying(draft -> {
            assertThat(draft.amount()).isEqualByComparingTo("80000");
            assertThat(draft.durationMonths()).isEqualTo(36);
        });
    }

    @Test
    void refusesInvalidValuesUnlinkedChatsAndCallsOutsideTelegram() {
        assertThat(tools.prepareCreditRequest(new BigDecimal("10"), 36, telegram)).startsWith("Invalid amount");
        assertThat(tools.prepareCreditRequest(new BigDecimal("80000"), 500, telegram)).startsWith("Invalid duration");
        assertThat(tools.prepareCreditRequest(new BigDecimal("80000"), 36, new ToolContext(Map.of())))
                .isEqualTo(CreditTools.TELEGRAM_ONLY);

        when(creditClient.isLinked("42")).thenReturn(false);
        assertThat(tools.prepareCreditRequest(new BigDecimal("80000"), 36, telegram)).isEqualTo(CreditTools.NOT_LINKED);
        assertThat(pending.current("42")).isEmpty();
    }

    @Test
    void followsOnlyTheRequestsOfTheLinkedChat() {
        when(creditClient.myRequests("42")).thenThrow(new CreditToolException("not linked"));

        assertThat(tools.getMyCreditRequests(telegram)).isEqualTo(CreditTools.NOT_LINKED);
        assertThat(tools.getMyCreditRequests(new ToolContext(Map.of()))).isEqualTo(CreditTools.TELEGRAM_ONLY);
    }

    @Test
    void unconfirmedRecapExpires() {
        Instant[] now = {Instant.parse("2026-12-21T10:00:00Z")};
        Clock clock = new Clock() {
            @Override
            public ZoneOffset getZone() {
                return ZoneOffset.UTC;
            }

            @Override
            public Clock withZone(java.time.ZoneId zone) {
                return this;
            }

            @Override
            public Instant instant() {
                return now[0];
            }
        };
        PendingCreditRequests drafts = new PendingCreditRequests(Duration.ofMinutes(10), clock);
        PendingCreditRequests.Draft draft = drafts.prepare("42", new BigDecimal("50000"), 24);

        now[0] = now[0].plusSeconds(601);

        assertThat(drafts.take("42", draft.id())).isEmpty();
        verifyNoInteractions(creditClient);
    }
}
