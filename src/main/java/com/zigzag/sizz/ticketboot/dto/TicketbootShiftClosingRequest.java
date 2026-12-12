package com.zigzag.sizz.ticketboot.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TicketbootShiftClosingRequest(
        @NotNull
        @Min(0) @Max(99_999_999)
        @JsonDeserialize(using = StrictIntegerDeserializer.class)
        Integer countedAmount,
        @Size(max = 500)
        String notes
) {
}
