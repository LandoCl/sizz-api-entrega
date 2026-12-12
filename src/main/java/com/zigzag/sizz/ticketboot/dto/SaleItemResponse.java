package com.zigzag.sizz.ticketboot.dto;

import java.util.UUID;

import com.zigzag.sizz.ticketboot.model.SaleItem;

public record SaleItemResponse(
        UUID id,
        UUID tariffId,
        UUID visitorTypeId,
        int quantity,
        int unitPrice,
        int subtotal
) {
    public static SaleItemResponse fromEntity(SaleItem item) {
        return new SaleItemResponse(
                item.getId(),
                item.getTariff().getId(),
                item.getVisitorType() == null ? null : item.getVisitorType().getId(),
                item.getQuantity(),
                item.getUnitPrice(),
                item.getSubtotal()
        );
    }
}