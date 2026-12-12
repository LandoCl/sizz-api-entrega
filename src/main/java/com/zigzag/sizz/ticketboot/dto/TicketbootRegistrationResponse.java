package com.zigzag.sizz.ticketboot.dto;

import java.time.Instant;

// Inscripción a evento buscada desde taquilla; saleFolio viene lleno si ya se pagó.
// amountCents es el costo del evento en centavos
public record TicketbootRegistrationResponse(
        String folio,
        String name,
        String eventTitle,
        Instant eventDate,
        int amountCents,
        String saleFolio
) {
}
