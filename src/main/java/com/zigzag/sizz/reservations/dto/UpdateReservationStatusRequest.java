package com.zigzag.sizz.reservations.dto;

import com.zigzag.sizz.reservations.model.ReservationStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateReservationStatusRequest(
        @NotNull ReservationStatus newStatus,
        @Size(max = 500) String reason
) {
}
