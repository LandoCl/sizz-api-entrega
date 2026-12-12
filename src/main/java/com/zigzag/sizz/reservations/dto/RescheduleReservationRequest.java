package com.zigzag.sizz.reservations.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record RescheduleReservationRequest(@NotNull UUID timeSlotId,
                                           @NotBlank @Size(max = 500) String reason) {
}