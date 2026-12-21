package org.emsi.EBank_Service.dto;

import org.emsi.EBank_Service.enums.OperationType;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OperationRequestDTO {

    @NotNull
    private OperationType type;

    @NotNull
    @Positive
    private Double amount;

    @Size(max = 255)
    private String description;
}
