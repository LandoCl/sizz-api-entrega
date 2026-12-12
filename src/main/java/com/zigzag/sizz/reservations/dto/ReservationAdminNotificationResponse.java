package com.zigzag.sizz.reservations.dto;

import com.zigzag.sizz.reservations.model.ReservationNotification;

import java.time.Instant;
import java.util.UUID;

public record ReservationAdminNotificationResponse(UUID id, UUID reservationId, String type,
                                                   String recipient, String sendStatus, int attempts,
                                                   String lastError, Instant lastAttemptAt,
                                                   Instant availableAt, Instant sentAt, Instant createdAt) {
    public static ReservationAdminNotificationResponse fromEntity(ReservationNotification notification) {
        return new ReservationAdminNotificationResponse(notification.getId(), notification.getReservation().getId(),
                notification.getType(), notification.getRecipient(), notification.getSendStatus(),
                notification.getAttempts(), notification.getLastError(), notification.getLastAttemptAt(),
                notification.getAvailableAt(), notification.getSentAt(), notification.getCreatedAt());
    }
}