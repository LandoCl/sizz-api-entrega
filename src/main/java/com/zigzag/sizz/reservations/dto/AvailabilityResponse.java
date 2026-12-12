package com.zigzag.sizz.reservations.dto;

import com.zigzag.sizz.reservations.model.TimeSlot;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.UUID;

public record AvailabilityResponse(
        UUID slotId,
        UUID activityId,
        String activityName,
        LocalDate slotDate,
        LocalTime startTime,
        LocalTime endTime,
        int maxCapacity,
        int reservedCount,
        int slotsLeft,
        String status
) {
    public static AvailabilityResponse fromEntity(TimeSlot slot) {
        return new AvailabilityResponse(
                slot.getId(),
                slot.getActivity() != null ? slot.getActivity().getId() : null,
                slot.getActivity() != null ? slot.getActivity().getName() : null,
                slot.getSlotDate(),
                slot.getStartTime(),
                slot.getEndTime(),
                slot.getMaxCapacity(),
                slot.getReservedCount(),
                slot.getSlotsLeft(),
                slot.getStatus()
        );
    }
}
