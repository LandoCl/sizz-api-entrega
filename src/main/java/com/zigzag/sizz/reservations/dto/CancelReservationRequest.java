package com.zigzag.sizz.reservations.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CancelReservationRequest(@NotBlank @Size(max = 500) String reason) {
}