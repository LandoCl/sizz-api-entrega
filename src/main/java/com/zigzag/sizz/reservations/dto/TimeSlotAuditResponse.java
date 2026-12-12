package com.zigzag.sizz.reservations.dto;

import com.zigzag.sizz.reservations.model.TimeSlotAudit;

import java.time.Instant;
import java.util.UUID;

public record TimeSlotAuditResponse(UUID id, UUID timeSlotId, String action, String changesJson,
                                   UUID userId, String reason, Instant createdAt) {
    public static TimeSlotAuditResponse fromEntity(TimeSlotAudit audit) {
        return new TimeSlotAuditResponse(audit.getId(), audit.getTimeSlotId(), audit.getAction(),
                audit.getChangesJson(), audit.getUserId(), audit.getReason(), audit.getCreatedAt());
    }
}