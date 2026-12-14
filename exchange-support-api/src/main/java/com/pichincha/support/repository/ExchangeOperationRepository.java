package com.pichincha.support.repository;

import com.pichincha.support.model.ExchangeOperation;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;

public interface ExchangeOperationRepository extends ReactiveCrudRepository<ExchangeOperation, Long> {
}
