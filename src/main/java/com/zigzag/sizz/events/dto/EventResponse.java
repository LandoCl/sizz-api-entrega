package com.zigzag.sizz.events.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.events.model.Event;
import com.zigzag.sizz.events.model.EventStatus;

public record EventResponse(
        UUID id,
        String title,
        String description,
        String category,
        String audience,
        String venue,
        Instant startDate,
        Instant endDate,
        Integer capacity,
        long costCents,
        EventStatus status,
        Instant closesAt,
        // Ids de la galería en orden; la primera es la portada
        List<UUID> imageIds
        ) {

    public static EventResponse fromEntity(Event event, List<UUID> imageIds) {
        return new EventResponse(
                event.getId(),
                event.getTitle(),
                event.getDescription(),
                event.getCategory(),
                event.getAudience(),
                event.getVenue(),
                event.getStartDate(),
                event.getEndDate(),
                event.getCapacity(),
                event.getCostCents(),
                event.getStatus(),
                event.getClosesAt(),
                imageIds
        );
    }
}
