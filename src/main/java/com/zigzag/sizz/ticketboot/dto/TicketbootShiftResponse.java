package com.zigzag.sizz.ticketboot.dto;

import java.time.Instant;
import java.util.UUID;

public record TicketbootShiftResponse(
        UUID id,
        String status,
        String cashierName,
        Instant openedAt,
        int openingAmount
) {
}
