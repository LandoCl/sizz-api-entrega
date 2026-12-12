package com.zigzag.sizz.reservations.dto;

import com.zigzag.sizz.reservations.model.ReservationNotification;

import java.time.Instant;
import java.util.UUID;

public record ReservationNotificationResponse(UUID id, UUID reservationId, String type,
                                              String sendStatus, int attempts,
                                              Instant createdAt, Instant sentAt) {
    public static ReservationNotificationResponse fromEntity(ReservationNotification notification) {
        return new ReservationNotificationResponse(notification.getId(), notification.getReservation().getId(),
                notification.getType(), notification.getSendStatus(), notification.getAttempts(),
                notification.getCreatedAt(), notification.getSentAt());
    }
}