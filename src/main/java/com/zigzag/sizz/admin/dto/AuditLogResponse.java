package com.zigzag.sizz.admin.dto;

import com.zigzag.sizz.admin.model.AuditLog;

import java.time.Instant;
import java.util.UUID;

public record AuditLogResponse(
        UUID id,
        UUID userId,
        String action,
        String entity,
        UUID entityId,
        String detail,
        String sourceIp,
        Instant createdAt
) {
    public static AuditLogResponse fromEntity(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getUser() != null ? log.getUser().getId() : null,
                log.getAction(),
                log.getEntity(),
                log.getEntityId(),
                log.getDetail(),
                log.getSourceIp(),
                log.getCreatedAt()
        );
    }
}
