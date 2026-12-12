package com.zigzag.sizz.portal.dto;

import java.time.LocalDate;
import java.util.UUID;

public record PublicTariffResponse(
        String visitorTypeName,
        Integer price,
        UUID id,
        String ticketName,
        LocalDate validFrom,
        LocalDate validUntil
) {
}
