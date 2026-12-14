package com.pichincha.support.service;

import com.pichincha.support.model.AuditAction;
import com.pichincha.support.model.AuditLog;
import com.pichincha.support.repository.AuditLogRepository;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;

/**
 * Escribe la traza de auditoría. Solo la usan los casos de uso internos; no se expone por endpoint.
 */
@Service
public class AuditService {

    public static final String ENTITY_EXCHANGE_RATE = "EXCHANGE_RATE";
    public static final String ENTITY_EXCHANGE_OPERATION = "EXCHANGE_OPERATION";

    private final AuditLogRepository repository;

    public AuditService(AuditLogRepository repository) {
        this.repository = repository;
    }

    public Mono<AuditLog> record(String entity, Long entityId, AuditAction action, String user, String detail) {
        AuditLog log = new AuditLog();
        log.setEntity(entity);
        log.setEntityId(entityId);
        log.setAction(action.name());
        log.setPerformedBy(user);
        log.setPerformedAt(LocalDateTime.now());
        log.setDetail(detail);
        return repository.save(log);
    }
}
