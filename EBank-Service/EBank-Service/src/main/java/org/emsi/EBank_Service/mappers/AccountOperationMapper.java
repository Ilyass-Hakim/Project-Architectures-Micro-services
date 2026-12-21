package org.emsi.EBank_Service.mappers;

import org.emsi.EBank_Service.dto.OperationResponseDTO;
import org.emsi.EBank_Service.entities.AccountOperation;
import org.springframework.stereotype.Component;

@Component
public class AccountOperationMapper {

    public OperationResponseDTO toResponse(AccountOperation operation) {
        return OperationResponseDTO.builder()
                .id(operation.getId())
                .accountId(operation.getAccountId())
                .type(operation.getType())
                .amount(operation.getAmount())
                .balanceAfter(operation.getBalanceAfter())
                .description(operation.getDescription())
                .operationDate(operation.getOperationDate())
                .build();
    }
}
