package com.pichincha.experience.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record ExchangeRequest(
        @Schema(description = "ID del usuario en GoREST", example = "7012345")
        @NotNull @Positive
        Long userId,

        @Schema(description = "Monto a convertir", example = "100.00")
        @NotNull @Positive @Digits(integer = 15, fraction = 2)
        BigDecimal amount,

        @Schema(description = "Moneda de origen (ISO 4217)", example = "USD")
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "debe ser un código ISO de 3 letras")
        String fromCurrency,

        @Schema(description = "Moneda de destino (ISO 4217)", example = "PEN")
        @NotBlank @Pattern(regexp = "^[A-Za-z]{3}$", message = "debe ser un código ISO de 3 letras")
        String toCurrency) {
}
