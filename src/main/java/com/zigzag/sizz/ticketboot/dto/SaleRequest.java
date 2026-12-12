package com.zigzag.sizz.ticketboot.dto;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record SaleRequest(
        @NotNull UUID cashierId,
        @Size(max = 300) String visitorName,
        @Email @Size(max = 320) String visitorEmail,
        LocalDate visitDate,
        @NotNull @Pattern(regexp = "CASH|CARD|MIXED") String paymentMethod,
        @PositiveOrZero @Max(99_999_999)
        @JsonDeserialize(using = StrictIntegerDeserializer.class)
        Integer cashAmount,
        @PositiveOrZero @Max(99_999_999)
        @JsonDeserialize(using = StrictIntegerDeserializer.class)
        Integer cardAmount,
        @NotEmpty List<@NotNull @Valid SaleItemRequest> items
) {
}