package com.pichincha.support.repository;

import com.pichincha.support.model.ExchangeRate;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface ExchangeRateRepository extends ReactiveCrudRepository<ExchangeRate, Long> {

    Mono<ExchangeRate> findByFromCurrencyAndToCurrency(String fromCurrency, String toCurrency);
}
