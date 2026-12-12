package com.zigzag.sizz.reservations.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record ReservationUpdateRequest(
        @Size(max = 200) String contactName,
        @Email @Size(max = 320) String contactEmail,
        @Size(max = 20) String contactPhone,
        @Size(max = 200) String institution,
        @Positive Integer visitorCount,
        @Size(max = 1000) String notes,
        List<@NotNull @Valid DetailRequest> details,
        @NotBlank @Size(max = 500) String reason
) {
}