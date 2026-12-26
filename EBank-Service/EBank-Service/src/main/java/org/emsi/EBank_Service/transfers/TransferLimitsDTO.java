package org.emsi.EBank_Service.transfers;

import java.math.BigDecimal;

public record TransferLimitsDTO(BigDecimal maxAmount, BigDecimal dailyLimit, BigDecimal sentToday) {
}
