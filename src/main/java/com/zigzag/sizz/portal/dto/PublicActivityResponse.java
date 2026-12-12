package com.zigzag.sizz.portal.dto;

import java.util.List;
import java.util.UUID;

public record PublicActivityResponse(
        UUID id,
        String name,
        String description,
        int durationMinutes,
        String topic,
        Integer minAge,
        Integer maxAge,
        String statusLabel,
        List<PublicTariffResponse> tariffs
) {
}
