package com.zigzag.sizz.reservations.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record TimeSlotExceptionRequest(UUID activityId,
                                       @NotNull LocalDate slotDate,
                                       @NotNull LocalTime startTime,
                                       @NotNull LocalTime endTime,
                                       @Positive int maxCapacity) {
}