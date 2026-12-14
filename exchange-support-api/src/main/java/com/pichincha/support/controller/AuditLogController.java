package com.pichincha.support.controller;

import com.pichincha.support.dto.AuditLogResponse;
import com.pichincha.support.service.AuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/audit-logs")
@Tag(name = "Auditoría", description = "Consulta de la traza de auditoría funcional")
public class AuditLogController {

    private final AuditService auditService;

    public AuditLogController(AuditService auditService) {
        this.auditService = auditService;
    }

    @GetMapping
    @Operation(summary = "Consultar trazas de auditoría",
            description = "Todos los filtros son opcionales y se combinan. Ordenado de la más reciente a la más antigua.")
    public Flux<AuditLogResponse> search(
            @Parameter(description = "EXCHANGE_RATE | EXCHANGE_OPERATION", example = "EXCHANGE_OPERATION")
            @RequestParam(required = false) String entity,
            @Parameter(description = "Id del registro auditado", example = "1")
            @RequestParam(required = false) Long entityId,
            @Parameter(description = "RATE_CREATED | RATE_UPDATED | EXCHANGE_PERFORMED", example = "EXCHANGE_PERFORMED")
            @RequestParam(required = false) String action,
            @Parameter(description = "Usuario que realizó la acción", example = "jose")
            @RequestParam(required = false) String performedBy) {
        return auditService.search(entity, entityId, action, performedBy);
    }
}
