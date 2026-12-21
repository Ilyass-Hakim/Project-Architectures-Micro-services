package org.emsi.EBank_Service.events;

import java.time.LocalDateTime;

import org.emsi.EBank_Service.enums.OperationType;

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
