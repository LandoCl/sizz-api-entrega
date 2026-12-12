package com.zigzag.sizz.ticketboot.dto;

import java.time.Instant;
import java.util.UUID;

public record TicketbootDashboardResponse(
        ActiveShift activeShift,
        long salesTotal,
        long salesCount,
        long ticketCount,
        long cashInDrawer,
        long cardPayments,
        long cardPaymentCount,
        long visitorsToday
) {
    public record ActiveShift(
            UUID id,
            String status,
            String cashierName,
            Instant openedAt,
            int openingAmount
    ) {
    }
}
