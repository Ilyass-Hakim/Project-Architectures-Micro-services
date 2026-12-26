package org.emsi.AI_Agent_Service.statement;

import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.List;

import org.emsi.AI_Agent_Service.credit.CreditMcpClient;
import org.emsi.AI_Agent_Service.credit.CreditToolException;
import org.emsi.AI_Agent_Service.credit.CreditTools;
import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class StatementTools {

    static final String TELEGRAM_ONLY = "Account statements are only available from the linked Telegram account.";
    static final String NOT_LINKED = "This Telegram account is not linked yet. The customer must generate a link code "
            + "in the E-Bank web space (Telegram section) and send /lier CODE here.";

    private final CreditMcpClient creditClient;
    private final StatementClient statementClient;

    public StatementTools(CreditMcpClient creditClient, StatementClient statementClient) {
        this.creditClient = creditClient;
        this.statementClient = statementClient;
    }

    @Tool(description = """
            Get the monthly account statements of the current customer: opening and closing balance,
            total credited, total debited and the list of operations of each account.""")
    public Object getMyStatements(
            @ToolParam(description = "Month in the format YYYY-MM, for example 2026-12. Empty for all months.",
                    required = false) String period,
            ToolContext context) {
        Object chatId = context == null ? null : context.getContext().get(CreditTools.CHAT_ID);
        if (chatId == null) return TELEGRAM_ONLY;
        String month = period == null || period.isBlank() ? null : period.trim();
        if (month != null) {
            try {
                YearMonth.parse(month);
            } catch (DateTimeParseException e) {
                return "Invalid month: use the format YYYY-MM, for example 2026-12.";
            }
        }
        Long customerId;
        try {
            customerId = creditClient.linkedCustomerId(chatId.toString());
        } catch (CreditToolException e) {
            return NOT_LINKED;
        }
        List<StatementView> statements = statementClient.statementsOf(customerId, month);
        return statements.isEmpty() ? "No statement has been generated for this period yet." : statements;
    }
}
