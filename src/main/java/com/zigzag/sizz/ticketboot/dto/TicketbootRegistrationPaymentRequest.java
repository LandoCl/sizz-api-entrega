package com.zigzag.sizz.ticketboot.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import tools.jackson.databind.annotation.JsonDeserialize;

// Mismas reglas de pago que una venta de boletos; importes en centavos
public record TicketbootRegistrationPaymentRequest(
        @NotNull
        @Pattern(regexp = "CASH|CARD|MIXED")
        String paymentMethod,
        @NotNull @Min(0) @Max(99_999_999)
        @JsonDeserialize(using = StrictCentsDeserializer.class)
        Integer cashAmountCents,
        @NotNull @Min(0) @Max(99_999_999)
        @JsonDeserialize(using = StrictCentsDeserializer.class)
        Integer cardAmountCents
) {
}
