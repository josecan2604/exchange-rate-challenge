package com.pichincha.experience.client.dto;

import java.math.BigDecimal;

public record SupportOperationRequest(
        Long userId,
        String userName,
        BigDecimal amount,
        String fromCurrency,
        String toCurrency,
        BigDecimal exchangeRate,
        BigDecimal convertedAmount) {
}
