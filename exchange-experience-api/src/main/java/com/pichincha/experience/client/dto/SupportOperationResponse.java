package com.pichincha.experience.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SupportOperationResponse(
        Long id,
        Long userId,
        String userName,
        BigDecimal amount,
        String fromCurrency,
        String toCurrency,
        BigDecimal exchangeRate,
        BigDecimal convertedAmount,
        LocalDateTime processDate,
        String createdBy) {
}
