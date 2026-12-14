package com.pichincha.support.service;

import com.pichincha.support.dto.AuditLogResponse;
import com.pichincha.support.model.AuditAction;
import com.pichincha.support.model.AuditLog;
import com.pichincha.support.repository.AuditLogRepository;
import org.springframework.data.domain.Sort;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * Escribe la traza de auditoría desde los casos de uso y permite consultarla.
 */
@Service
public class AuditService {

    public static final String ENTITY_EXCHANGE_RATE = "EXCHANGE_RATE";
    public static final String ENTITY_EXCHANGE_OPERATION = "EXCHANGE_OPERATION";

    private final AuditLogRepository repository;
    private final R2dbcEntityTemplate template;

    public AuditService(AuditLogRepository repository, R2dbcEntityTemplate template) {
        this.repository = repository;
        this.template = template;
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

    /** Consulta la traza con filtros opcionales, de la más reciente a la más antigua. */
    public Flux<AuditLogResponse> search(String entity, Long entityId, String action, String performedBy) {
        Criteria criteria = Criteria.empty();
        if (hasText(entity)) {
            criteria = criteria.and("entity").is(entity.trim().toUpperCase(Locale.ROOT));
        }
        if (entityId != null) {
            criteria = criteria.and("entityId").is(entityId);
        }
        if (hasText(action)) {
            criteria = criteria.and("action").is(action.trim().toUpperCase(Locale.ROOT));
        }
        if (hasText(performedBy)) {
            criteria = criteria.and("performedBy").is(performedBy.trim());
        }

        Query query = Query.query(criteria).sort(Sort.by(Sort.Direction.DESC, "id"));
        return template.select(AuditLog.class)
                .matching(query)
                .all()
                .map(AuditLogResponse::from);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
