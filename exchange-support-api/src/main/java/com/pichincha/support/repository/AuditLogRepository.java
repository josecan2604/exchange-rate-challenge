package com.pichincha.support.repository;

import com.pichincha.support.model.AuditLog;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

public interface AuditLogRepository extends ReactiveCrudRepository<AuditLog, Long> {

    Flux<AuditLog> findByEntityAndEntityIdOrderById(String entity, Long entityId);
}
