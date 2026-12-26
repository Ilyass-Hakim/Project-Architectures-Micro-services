package org.emsi.Credit_Service.events;

import java.math.BigDecimal;

import org.emsi.Credit_Service.entities.CreditRequest;

public record CreditEvent(String reference, Long customerId, String channel, String status, BigDecimal amount,
                          Integer durationMonths, String submittedAt, String decidedAt) {

    public static CreditEvent from(CreditRequest credit) {
        return new CreditEvent(credit.getReference(), credit.getCustomerId(), credit.getChannel().name(),
                credit.getStatus().name(), credit.getAmount(), credit.getDurationMonths(),
                credit.getSubmittedAt().toString(),
                credit.getDecidedAt() == null ? null : credit.getDecidedAt().toString());
    }
}
