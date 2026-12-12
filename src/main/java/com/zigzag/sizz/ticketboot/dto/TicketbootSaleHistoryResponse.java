package com.zigzag.sizz.ticketboot.dto;

import java.time.Instant;
import java.time.LocalDate;

public record TicketbootSaleHistoryResponse(
        String folio,
        Instant createdAt,
        LocalDate visitDate,
        int total,
        int cashAmount,
        int cardAmount,
        long ticketCount,
        String paymentMethod,
        String status,
        TicketbootRefundResponse refund,
        boolean entryRegistered
) {
}
