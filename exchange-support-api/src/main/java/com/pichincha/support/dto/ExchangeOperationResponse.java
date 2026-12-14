package com.pichincha.support.dto;

import com.pichincha.support.model.ExchangeOperation;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ExchangeOperationResponse(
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

    public static ExchangeOperationResponse from(ExchangeOperation entity) {
        return new ExchangeOperationResponse(
                entity.getId(),
                entity.getUserId(),
                entity.getUserName(),
                entity.getAmount(),
                entity.getFromCurrency(),
                entity.getToCurrency(),
                entity.getExchangeRate(),
                entity.getConvertedAmount(),
                entity.getProcessDate(),
                entity.getCreatedBy());
    }
}
