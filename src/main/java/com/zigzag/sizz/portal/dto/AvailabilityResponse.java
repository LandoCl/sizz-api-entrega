package com.zigzag.sizz.portal.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record AvailabilityResponse(
        UUID slotId,
        LocalDate slotDate,
        LocalTime startTime,
        LocalTime endTime,
        int maxCapacity,
        int reservedCount,
        int slotsLeft,
        String status
) {
}
