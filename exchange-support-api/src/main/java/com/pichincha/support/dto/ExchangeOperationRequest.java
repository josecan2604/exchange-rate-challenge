package com.pichincha.support.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record ExchangeOperationRequest(
        @Schema(example = "7012345")
        @NotNull @Positive
        Long userId,

        @Schema(example = "Ravi Sharma")
        @NotBlank
        String userName,

        @Schema(example = "100.00")
        @NotNull @Positive
        BigDecimal amount,

        @Schema(example = "USD")
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "debe ser un código ISO de 3 letras")
        String fromCurrency,

        @Schema(example = "PEN")
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "debe ser un código ISO de 3 letras")
        String toCurrency,

        @Schema(example = "3.75")
        @NotNull @Positive
        BigDecimal exchangeRate,

        @Schema(example = "375.00")
        @NotNull @Positive
        BigDecimal convertedAmount) {
}
