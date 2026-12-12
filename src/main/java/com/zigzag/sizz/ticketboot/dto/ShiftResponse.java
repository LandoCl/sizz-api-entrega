package com.zigzag.sizz.ticketboot.dto;

import java.time.Instant;
import java.util.UUID;

import com.zigzag.sizz.ticketboot.model.Shift;

public record ShiftResponse(
        UUID id,
        UUID cashierId,
        Instant openedAt,
        Instant closedAt,
        int openingAmount,
        Integer closingAmount,
        String status,
        String note
) {
    public static ShiftResponse fromEntity(Shift shift) {
        return new ShiftResponse(
                shift.getId(),
                shift.getUser().getId(),
                shift.getOpenedAt(),
                shift.getClosedAt(),
                shift.getOpeningAmount(),
                shift.getClosingAmount(),
                shift.getStatus(),
                shift.getNote()
        );
    }
}