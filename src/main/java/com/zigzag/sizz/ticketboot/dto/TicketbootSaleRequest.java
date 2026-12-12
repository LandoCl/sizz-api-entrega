package com.zigzag.sizz.ticketboot.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record TicketbootSaleRequest(
        @NotNull LocalDate visitDate,
        @NotNull
        @Pattern(regexp = "CASH|CARD|MIXED")
        String paymentMethod,
        @NotNull @Min(0) @Max(99_999_999)
        @JsonDeserialize(using = StrictIntegerDeserializer.class)
        Integer cashAmount,
        @NotNull @Min(0) @Max(99_999_999)
        @JsonDeserialize(using = StrictIntegerDeserializer.class)
        Integer cardAmount,
        @NotEmpty List<@NotNull @Valid SaleItem> items
) {
    public record SaleItem(
            @NotNull UUID tariffId,
            @NotNull @Min(1) Integer quantity
    ) {
    }
}
