package com.zigzag.sizz.ticketboot.dto;

import java.time.LocalDate;

public record PublicTicketResponse(
        String folio,
        int visitors,
        LocalDate visitDate,
        String status
) {
}
