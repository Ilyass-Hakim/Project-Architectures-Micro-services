package org.emsi.AI_Agent_Service.credit;

import java.math.BigDecimal;

public record CreditRequestView(String reference, BigDecimal amount, Integer durationMonths, String channel,
                                String status, String decisionReason, String submittedAt, String decidedAt) {
}
