package com.zigzag.sizz.ticketboot.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

class TicketbootRegistrationPaymentRequestTest {

    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void acceptsWholeCents() {
        var request = json.readValue(
                "{\"paymentMethod\":\"CASH\",\"cashAmountCents\":4205,\"cardAmountCents\":0}",
                TicketbootRegistrationPaymentRequest.class);

        assertEquals(4205, request.cashAmountCents());
        assertEquals(0, request.cardAmountCents());
    }

    @Test
    void rejectsFractionalCents() {
        assertThrows(JacksonException.class, () -> json.readValue(
                "{\"paymentMethod\":\"CASH\",\"cashAmountCents\":50.99,\"cardAmountCents\":0}",
                TicketbootRegistrationPaymentRequest.class));
        assertThrows(JacksonException.class, () -> json.readValue(
                "{\"paymentMethod\":\"CARD\",\"cashAmountCents\":0,\"cardAmountCents\":50.99}",
                TicketbootRegistrationPaymentRequest.class));
    }
}
