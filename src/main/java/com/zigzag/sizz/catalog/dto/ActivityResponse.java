package com.zigzag.sizz.catalog.dto;

import com.zigzag.sizz.catalog.model.Activity;

import java.time.Instant;
import java.util.UUID;

public record ActivityResponse(
        UUID id,
        String name,
        String description,
        int duration,
        boolean active,
        Instant createdAt,
        Instant updatedAt,
        String topic,
        Integer minAge,
        Integer maxAge,
        Integer maxCapacity,
        String location,
        String targetAudience,
        String status,
        int catalogOrder,
        String color,
        String tag,
        boolean showInCatalog,
        boolean isReservable
) {
    public static ActivityResponse fromEntity(Activity activity) {
        return new ActivityResponse(
                activity.getId(),
                activity.getName(),
                activity.getDescription(),
                activity.getDuration(),
                activity.isActive(),
                activity.getCreatedAt(),
                activity.getUpdatedAt(),
                activity.getTopic(),
                activity.getMinAge(),
                activity.getMaxAge(),
                activity.getMaxCapacity(),
                activity.getLocation(),
                activity.getTargetAudience(),
                activity.getStatus(),
                activity.getCatalogOrder(),
                activity.getColor(),
                activity.getTag(),
                activity.isShowInCatalog(),
                activity.isReservable()
        );
    }
}
