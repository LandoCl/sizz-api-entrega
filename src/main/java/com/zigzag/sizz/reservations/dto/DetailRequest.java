package com.zigzag.sizz.reservations.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.util.UUID;

public record DetailRequest(
        @NotNull UUID visitorTypeId,
        @Positive int quantity
) {
}
