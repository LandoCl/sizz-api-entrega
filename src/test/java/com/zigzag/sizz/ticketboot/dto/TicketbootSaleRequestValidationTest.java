package com.zigzag.sizz.ticketboot.dto;

import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Set;

import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;

class TicketbootSaleRequestValidationTest {

    @Test
    void bothCheckoutRequestsRejectNullItems() {
        try (var validatorFactory = Validation.buildDefaultValidatorFactory()) {
            var validator = validatorFactory.getValidator();
            var saleRequest = new TicketbootSaleRequest(
                    LocalDate.now(),
                    "CASH",
                    100,
                    0,
                    Arrays.asList((TicketbootSaleRequest.SaleItem) null));
            var cancellationRequest = new TicketbootSaleCancellationRequest(
                    LocalDate.now(),
                    Arrays.asList((TicketbootSaleRequest.SaleItem) null));

            Set<ConstraintViolation<TicketbootSaleRequest>> saleViolations =
                    validator.validate(saleRequest);
            Set<ConstraintViolation<TicketbootSaleCancellationRequest>> cancellationViolations =
                    validator.validate(cancellationRequest);

            assertFalse(saleViolations.isEmpty());
            assertFalse(cancellationViolations.isEmpty());
        }
    }
}
