package org.emsi.Credit_Service.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreditRequestDTO {

    @NotNull
    private Long customerId;

    @NotNull
    @DecimalMin("1000")
    @DecimalMax("5000000")
    private BigDecimal amount;

    @NotNull
    @Min(6)
    @Max(360)
    private Integer durationMonths;
}
