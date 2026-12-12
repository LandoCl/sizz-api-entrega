package com.zigzag.sizz.ticketboot.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SaleItemRequest(
        @NotNull UUID tariffId,
        @Positive int quantity
) {
}