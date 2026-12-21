package org.emsi.Credit_Service.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.emsi.Credit_Service.enums.Channel;
import org.emsi.Credit_Service.enums.CreditStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreditResponseDTO {
    private String reference;
    private Long customerId;
    private BigDecimal amount;
    private Integer durationMonths;
    private Channel channel;
    private CreditStatus status;
    private String decisionReason;
    private LocalDateTime submittedAt;
    private LocalDateTime decidedAt;
}
