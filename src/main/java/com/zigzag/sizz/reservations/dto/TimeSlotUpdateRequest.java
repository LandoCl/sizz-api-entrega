package com.zigzag.sizz.reservations.dto;

import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalTime;

public record TimeSlotUpdateRequest(LocalTime startTime, LocalTime endTime,
                                    @Positive Integer maxCapacity,
                                    @Size(max = 500) String reason) {
}