package org.emsi.EBank_Service.dto;

import java.time.LocalDateTime;

import org.emsi.EBank_Service.enums.OperationType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OperationResponseDTO {
    private Long id;
    private String accountId;
    private OperationType type;
    private Double amount;
    private Double balanceAfter;
    private String description;
    private LocalDateTime operationDate;
}
