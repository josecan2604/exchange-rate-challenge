package com.pichincha.support.dto;

import com.pichincha.support.model.ExchangeRate;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record ExchangeRateResponse(
        Long id,
        String fromCurrency,
        String toCurrency,
        BigDecimal rate,
        String createdBy,
        LocalDateTime createdAt,
        String updatedBy,
        LocalDateTime updatedAt) {

    public static ExchangeRateResponse from(ExchangeRate entity) {
        return new ExchangeRateResponse(
                entity.getId(),
                entity.getFromCurrency(),
                entity.getToCurrency(),
                entity.getRate(),
                entity.getCreatedBy(),
                entity.getCreatedAt(),
                entity.getUpdatedBy(),
                entity.getUpdatedAt());
    }
}
