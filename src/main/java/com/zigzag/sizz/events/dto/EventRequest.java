package com.zigzag.sizz.events.dto;

import java.time.Instant;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

public record EventRequest(
        @NotBlank @Size(max = 300) String title,
        String description,
        @Size(max = 60) String category,
        @Size(max = 60) String audience,
        @Size(max = 200) String venue,
        Instant startDate,
        Instant endDate,
        @Positive Integer capacity,
        @PositiveOrZero @Max(10_000_000_000L) @JsonDeserialize(using = EventCostCentsDeserializer.class) Long costCents
) {
}
