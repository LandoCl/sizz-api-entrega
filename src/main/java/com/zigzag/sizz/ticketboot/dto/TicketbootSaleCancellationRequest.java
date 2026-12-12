package com.zigzag.sizz.ticketboot.dto;

import java.time.LocalDate;
import java.util.List;

import com.zigzag.sizz.ticketboot.dto.TicketbootSaleRequest.SaleItem;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

public record TicketbootSaleCancellationRequest(
        @NotNull LocalDate visitDate,
        @NotEmpty List<@NotNull @Valid SaleItem> items
) {
}
