package com.zigzag.sizz.ticketboot.dto;

import java.util.UUID;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ShiftRequest(
        @NotNull UUID cashierId,
        @NotNull @Min(0) @Max(99_999_999)
        @JsonDeserialize(using = StrictIntegerDeserializer.class)
        Integer openingAmount
) {
}