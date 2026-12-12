package com.zigzag.sizz.ticketboot.dto;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CancelSaleRequest(
        @NotNull UUID cancelledById,
        @NotBlank @Size(max = 500) String reason
) {
}