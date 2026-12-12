package com.zigzag.sizz.reservations.dto;

import com.zigzag.sizz.reservations.model.Reservation;

public record ReservationLetterDiscountResponse(String letterNumber, int percentage, String reason) {
    public static ReservationLetterDiscountResponse fromEntity(Reservation reservation) {
        if (reservation.getDiscountPercentage() == null) return null;
        return new ReservationLetterDiscountResponse(reservation.getDiscountLetterNumber(),
                reservation.getDiscountPercentage(), reservation.getDiscountReason());
    }
}
