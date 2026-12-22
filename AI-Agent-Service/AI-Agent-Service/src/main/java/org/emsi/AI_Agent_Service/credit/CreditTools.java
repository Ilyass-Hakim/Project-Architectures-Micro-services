package org.emsi.AI_Agent_Service.credit;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.ai.chat.model.ToolContext;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

@Component
public class CreditTools {

    public static final String CHAT_ID = "chatId";

    static final BigDecimal MIN_AMOUNT = new BigDecimal("1000");
    static final BigDecimal MAX_AMOUNT = new BigDecimal("5000000");
    static final int MIN_DURATION = 6;
    static final int MAX_DURATION = 360;

    static final String TELEGRAM_ONLY = "Credit requests are only available from the linked Telegram account.";
    static final String NOT_LINKED = "This Telegram account is not linked yet. The customer must generate a link code "
            + "in the E-Bank web space (Telegram section) and send /lier CODE here.";

    private final CreditMcpClient creditClient;
    private final PendingCreditRequests pending;

    public CreditTools(CreditMcpClient creditClient, PendingCreditRequests pending) {
        this.creditClient = creditClient;
        this.pending = pending;
    }

    @Tool(description = """
            Prepare a credit request for the current customer once both the amount and the duration are known.
            It does NOT submit anything: the customer receives a recap with Confirm and Cancel buttons and the
            request is only created when they press Confirm.""")
    public String prepareCreditRequest(
            @ToolParam(description = "Amount in MAD, between 1000 and 5000000") BigDecimal amount,
            @ToolParam(description = "Duration in months, between 6 and 360") Integer durationMonths,
            ToolContext context) {
        String chatId = chatId(context);
        if (chatId == null) return TELEGRAM_ONLY;
        if (amount == null || amount.compareTo(MIN_AMOUNT) < 0 || amount.compareTo(MAX_AMOUNT) > 0) {
            return "Invalid amount: it must be between 1000 and 5000000 MAD. Ask the customer again.";
        }
        if (durationMonths == null || durationMonths < MIN_DURATION || durationMonths > MAX_DURATION) {
            return "Invalid duration: it must be between 6 and 360 months. Ask the customer again.";
        }
        if (!creditClient.isLinked(chatId)) return NOT_LINKED;
        pending.prepare(chatId, amount, durationMonths);
        return "Recap ready. The customer now sees the recap with Confirm and Cancel buttons. "
                + "Tell them briefly to check it and press Confirm; nothing is submitted before that.";
    }

    @Tool(description = "List the credit requests of the current customer with their status and decision")
    public Object getMyCreditRequests(ToolContext context) {
        String chatId = chatId(context);
        if (chatId == null) return TELEGRAM_ONLY;
        try {
            List<CreditRequestView> requests = creditClient.myRequests(chatId);
            return requests.isEmpty() ? "The customer has no credit request yet." : requests;
        } catch (CreditToolException e) {
            return NOT_LINKED;
        }
    }

    @Tool(description = "Get the status of one credit request of the current customer by its reference")
    public Object getCreditRequestStatus(
            @ToolParam(description = "Reference of the request, for example CR-20261221-ABC123") String reference,
            ToolContext context) {
        String chatId = chatId(context);
        if (chatId == null) return TELEGRAM_ONLY;
        try {
            return creditClient.status(chatId, reference);
        } catch (CreditToolException e) {
            return "No credit request of this customer has this reference, or the account is not linked.";
        }
    }

    private static String chatId(ToolContext context) {
        if (context == null) return null;
        Object chatId = context.getContext().get(CHAT_ID);
        return chatId == null ? null : chatId.toString();
    }
}
