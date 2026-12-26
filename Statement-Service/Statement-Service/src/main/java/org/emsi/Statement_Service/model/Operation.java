package org.emsi.Statement_Service.model;

import java.time.LocalDateTime;

public record Operation(Long id, String accountId, String type, Double amount, Double balanceAfter,
                        String description, LocalDateTime operationDate) {

    public double signedAmount() {
        return "DEBIT".equals(type) ? -amount : amount;
    }
}
