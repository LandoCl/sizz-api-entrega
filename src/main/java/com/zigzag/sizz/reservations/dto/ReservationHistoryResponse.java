package com.zigzag.sizz.reservations.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Tarea 13: DTO mínimo de historial para evitar lazy loading y exposición de credenciales.
 */
public record ReservationHistoryResponse(
        UUID historyId,
        UUID reservationId,
        UUID userId,
        String previousStatus,
        String newStatus,
        String reason,
        String action,
        String changesJson,
        Instant createdAt
) {
    public static ReservationHistoryResponse fromEntity(
            com.zigzag.sizz.reservations.model.ReservationHistory history) {
        return new ReservationHistoryResponse(
                history.getId(),
                history.getReservation().getId(),
                history.getUser() != null ? history.getUser().getId() : null,
                history.getPreviousStatus(),
                history.getNewStatus(),
                history.getReason(),
                history.getAction(),
                history.getChangesJson(),
                history.getCreatedAt()
        );
    }
}
