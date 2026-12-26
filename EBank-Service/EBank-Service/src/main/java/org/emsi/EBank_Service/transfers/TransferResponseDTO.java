package org.emsi.EBank_Service.transfers;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransferResponseDTO(String reference, String sourceAccountId, String destinationAccountId,
                                  BigDecimal amount, String currency, String description, String direction,
                                  LocalDateTime createdAt) {

    public static TransferResponseDTO of(Transfer transfer, String direction) {
        return new TransferResponseDTO(transfer.getReference(), transfer.getSourceAccountId(),
                transfer.getDestinationAccountId(), transfer.getAmount(), transfer.getCurrency(),
                transfer.getDescription(), direction, transfer.getCreatedAt());
    }
}
