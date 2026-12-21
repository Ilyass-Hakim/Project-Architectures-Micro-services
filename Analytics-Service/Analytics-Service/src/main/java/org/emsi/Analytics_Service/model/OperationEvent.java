package org.emsi.Analytics_Service.model;

import java.time.LocalDateTime;

public record OperationEvent(
        Long operationId,
        String accountId,
        Long customerId,
        OperationType type,
        Double amount,
        String currency,
        Double balanceAfter,
        LocalDateTime operationDate) {
}
