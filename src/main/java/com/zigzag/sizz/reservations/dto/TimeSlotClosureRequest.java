package com.zigzag.sizz.reservations.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record TimeSlotClosureRequest(UUID activityId,
                                     @NotNull LocalDate fromDate,
                                     @NotNull LocalDate toDate,
                                     @NotBlank @Size(max = 500) String reason) {
}