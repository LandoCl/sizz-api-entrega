package com.zigzag.sizz.ticketboot.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TicketbootSaleCancelRequest(
        @NotBlank @Size(max = 500) String reason
) {
}
