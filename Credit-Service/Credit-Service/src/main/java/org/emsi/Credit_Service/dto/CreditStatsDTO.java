package org.emsi.Credit_Service.dto;

import java.time.LocalDate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreditStatsDTO {
    private LocalDate from;
    private LocalDate to;
    private long total;
    private long pending;
    private long accepted;
    private long rejected;
    private Long averageDecisionDelaySeconds;
}
