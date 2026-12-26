package org.emsi.AI_Agent_Service.statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;

import org.emsi.AI_Agent_Service.credit.CreditMcpClient;
import org.emsi.AI_Agent_Service.credit.CreditToolException;
import org.emsi.AI_Agent_Service.credit.CreditTools;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.model.ToolContext;

class StatementToolsTests {

    private final CreditMcpClient creditClient = mock(CreditMcpClient.class);
    private final StatementClient statementClient = mock(StatementClient.class);
    private final StatementTools tools = new StatementTools(creditClient, statementClient);
    private final ToolContext telegram = new ToolContext(Map.of(CreditTools.CHAT_ID, "42"));

    @Test
    void readsTheStatementsOfTheCustomerLinkedToTheChat() {
        StatementView december = new StatementView("acc-1", "2026-12", "MAD", 10000, 12250, 3000, 750, 2, List.of());
        when(creditClient.linkedCustomerId("42")).thenReturn(2L);
        when(statementClient.statementsOf(2L, "2026-12")).thenReturn(List.of(december));

        assertThat(tools.getMyStatements("2026-12", telegram)).isEqualTo(List.of(december));
    }

    @Test
    void refusesUnlinkedChatsInvalidMonthsAndCallsOutsideTelegram() {
        when(creditClient.linkedCustomerId("42")).thenThrow(new CreditToolException("not linked"));

        assertThat(tools.getMyStatements("2026-12", telegram)).isEqualTo(StatementTools.NOT_LINKED);
        assertThat(tools.getMyStatements("décembre", telegram)).asString().startsWith("Invalid month");
        assertThat(tools.getMyStatements(null, new ToolContext(Map.of()))).isEqualTo(StatementTools.TELEGRAM_ONLY);
        verifyNoInteractions(statementClient);
    }

    @Test
    void saysWhenNoStatementExistsYet() {
        when(creditClient.linkedCustomerId("42")).thenReturn(2L);
        when(statementClient.statementsOf(2L, null)).thenReturn(List.of());

        assertThat(tools.getMyStatements("", telegram)).asString().startsWith("No statement");
    }
}
