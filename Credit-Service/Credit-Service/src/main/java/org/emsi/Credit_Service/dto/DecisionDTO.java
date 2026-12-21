package org.emsi.Credit_Service.dto;

import org.emsi.Credit_Service.enums.CreditStatus;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DecisionDTO {

    @NotNull
    private CreditStatus decision;

    @Size(max = 500)
    private String reason;
}
