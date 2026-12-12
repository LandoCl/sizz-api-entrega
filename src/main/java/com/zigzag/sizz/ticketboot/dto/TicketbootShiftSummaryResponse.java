package com.zigzag.sizz.ticketboot.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TicketbootShiftSummaryResponse(
        UUID id,
        String cashierName,
        Instant openedAt,
        Instant closedAt,
        int openingAmount,
        long expectedCash,
        Integer countedCash,
        Long cashDifference,
        long grossSales,
        long cancellationTotal,
        long refundTotal,
        long cashRefunds,
        long cardRefunds,
        long refundCount,
        long netSales,
        long cashSales,
        long cardSales,
        long salesCount,
        long cancellationCount,
        long ticketCount,
        String openingNotes,
        String closingNotes,
        List<Sale> sales,
        List<TicketCategory> ticketCategories
) {
    public record TicketCategory(
            String name,
            long ticketCount
    ) {
    }

    public record Sale(
            String folio,
            Instant createdAt,
            int total,
            long ticketCount,
            String paymentMethod,
            String status,
            int cashAmount,
            int cardAmount,
            TicketbootRefundResponse refund
    ) {
    }
}
