package com.zigzag.sizz.ticketboot.dto;

import java.time.Instant;
import java.util.UUID;

public record TicketbootRefundResponse(
        UUID id,
        int amount,
        int cashAmount,
        int cardAmount,
        String paymentMethod,
        Instant createdAt,
        UUID refundedBy,
        String reason,
        String status
) {
}
