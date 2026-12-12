package com.zigzag.sizz.reservations.dto;

import com.zigzag.sizz.reservations.model.ReservationDetail;

import java.util.UUID;

public record ReservationDetailResponse(
        UUID id,
        UUID visitorTypeId,
        String visitorTypeName,
        int quantity
) {
    public static ReservationDetailResponse fromEntity(ReservationDetail detail) {
        return new ReservationDetailResponse(
                detail.getId(),
                detail.getVisitorType() != null ? detail.getVisitorType().getId() : null,
                detail.getVisitorType() != null ? detail.getVisitorType().getName() : null,
                detail.getQuantity()
        );
    }
}
