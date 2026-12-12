package com.zigzag.sizz.reservations.dto;

import com.zigzag.sizz.reservations.model.ReservationFormFieldType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public final class ReservationFormRequests {
    private ReservationFormRequests() {
    }

    public record Form(@NotBlank @Size(max = 200) String name, UUID activityId,
                       @NotNull @Size(min = 1, max = 30) List<@NotNull @Valid Section> sections) {
    }

    public record Section(@NotBlank @Size(max = 80) String id,
                          @NotBlank @Size(max = 200) String name,
                          @PositiveOrZero Integer sortOrder,
                          @NotNull @Size(min = 1, max = 50) List<@NotNull @Valid Field> fields) {
    }

    public record Field(@NotBlank @Size(max = 80) String id,
                        @NotBlank @Size(max = 200) String label,
                        @NotNull ReservationFormFieldType type,
                        boolean required,
                        @PositiveOrZero Integer sortOrder,
                        @NotNull @Size(max = 100) List<@NotBlank @Size(max = 200) String> options,
                        @Size(max = 1000) String helpText,
                        @PositiveOrZero Integer minLength,
                        @PositiveOrZero Integer maxLength,
                        BigDecimal minValue,
                        BigDecimal maxValue) {
    }
}