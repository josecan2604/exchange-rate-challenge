package com.pichincha.experience.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SupportRateResponse(Long id, String fromCurrency, String toCurrency, BigDecimal rate) {
}
