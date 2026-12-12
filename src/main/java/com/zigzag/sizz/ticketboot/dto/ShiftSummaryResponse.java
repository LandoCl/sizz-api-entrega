package com.zigzag.sizz.ticketboot.dto;

import java.util.UUID;

public record ShiftSummaryResponse(
        UUID shiftId,
        int openingAmount,
        long cashTotal,
        long cardTotal,
        long total,
        long completedSales,
        long cancelledSales,
        long expectedCash
) {
}
