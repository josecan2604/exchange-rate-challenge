package com.pichincha.support.dto;

import com.pichincha.support.model.AuditLog;

import java.time.LocalDateTime;

public record AuditLogResponse(
        Long id,
        String entity,
        Long entityId,
        String action,
        String performedBy,
        LocalDateTime performedAt,
        String detail) {

    public static AuditLogResponse from(AuditLog entity) {
        return new AuditLogResponse(
                entity.getId(),
                entity.getEntity(),
                entity.getEntityId(),
                entity.getAction(),
                entity.getPerformedBy(),
                entity.getPerformedAt(),
                entity.getDetail());
    }
}
