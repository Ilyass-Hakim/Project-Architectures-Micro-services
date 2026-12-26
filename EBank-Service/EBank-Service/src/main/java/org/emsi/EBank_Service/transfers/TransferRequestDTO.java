package org.emsi.EBank_Service.transfers;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TransferRequestDTO(
        @NotBlank @Size(max = 64) String sourceAccountId,
        @NotBlank @Size(max = 64) String destinationAccountId,
        @NotNull @DecimalMin("0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
        @Size(max = 100) String description) {
}
