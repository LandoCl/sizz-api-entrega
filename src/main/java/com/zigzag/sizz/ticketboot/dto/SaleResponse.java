package com.zigzag.sizz.ticketboot.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.ticketboot.model.Sale;
import com.zigzag.sizz.ticketboot.model.SaleItem;

public record SaleResponse(
        UUID id,
        String folio,
        UUID shiftId,
        UUID cashierId,
        String visitorName,
        String visitorEmail,
        LocalDate visitDate,
        String paymentMethod,
        int cashAmount,
        int cardAmount,
        int total,
        String status,
        String cancelReason,
        Instant cancelledAt,
        Instant createdAt,
        List<SaleItemResponse> items
) {
    public static SaleResponse fromEntity(Sale sale, List<SaleItem> items) {
        return new SaleResponse(
                sale.getId(),
                sale.getFolio(),
                sale.getShift().getId(),
                sale.getCashier().getId(),
                sale.getVisitorName(),
                sale.getVisitorEmail(),
                sale.getVisitDate(),
                sale.getPaymentMethod(),
                sale.getCashAmount(),
                sale.getCardAmount(),
                sale.getTotal(),
                sale.getStatus(),
                sale.getCancelReason(),
                sale.getCancelledAt(),
                sale.getCreatedAt(),
                items.stream().map(SaleItemResponse::fromEntity).toList()
        );
    }
}