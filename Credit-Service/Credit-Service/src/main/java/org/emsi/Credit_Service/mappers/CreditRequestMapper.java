package org.emsi.Credit_Service.mappers;

import org.emsi.Credit_Service.dto.CreditResponseDTO;
import org.emsi.Credit_Service.entities.CreditRequest;
import org.springframework.stereotype.Component;

@Component
public class CreditRequestMapper {

    public CreditResponseDTO toResponse(CreditRequest request) {
        return CreditResponseDTO.builder()
                .reference(request.getReference())
                .customerId(request.getCustomerId())
                .amount(request.getAmount())
                .durationMonths(request.getDurationMonths())
                .channel(request.getChannel())
                .status(request.getStatus())
                .decisionReason(request.getDecisionReason())
                .submittedAt(request.getSubmittedAt())
                .decidedAt(request.getDecidedAt())
                .build();
    }
}
