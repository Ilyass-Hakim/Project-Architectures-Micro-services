package org.emsi.Analytics_Service.model;

import java.math.BigDecimal;

public record CreditEvent(String reference, Long customerId, String channel, String status, BigDecimal amount,
                          Integer durationMonths, String submittedAt, String decidedAt) {
}
