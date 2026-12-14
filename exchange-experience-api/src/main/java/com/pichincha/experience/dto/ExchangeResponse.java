package com.pichincha.experience.dto;

import com.pichincha.experience.client.dto.SupportOperationResponse;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ExchangeResponse(
        Long operationId,
        Long userId,
        String userName,
        BigDecimal amount,
        String fromCurrency,
        String toCurrency,
        BigDecimal exchangeRate,
        BigDecimal convertedAmount,
        LocalDateTime processDate,
        String requestedBy) {

    public static ExchangeResponse from(SupportOperationResponse operation) {
        return new ExchangeResponse(
                operation.id(),
                operation.userId(),
                operation.userName(),
                operation.amount(),
                operation.fromCurrency(),
                operation.toCurrency(),
                operation.exchangeRate(),
                operation.convertedAmount(),
                operation.processDate(),
                operation.createdBy());
    }
}
