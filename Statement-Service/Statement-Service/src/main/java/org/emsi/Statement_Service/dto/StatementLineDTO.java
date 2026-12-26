package org.emsi.Statement_Service.dto;

import java.time.LocalDateTime;

public record StatementLineDTO(LocalDateTime operationDate, String type, double amount, double balanceAfter,
                               String description) {
}
