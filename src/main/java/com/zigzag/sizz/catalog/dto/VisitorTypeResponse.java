package com.zigzag.sizz.catalog.dto;

import com.zigzag.sizz.catalog.model.VisitorType;

import java.util.UUID;

public record VisitorTypeResponse(
        UUID id,
        String code,
        String name,
        boolean active
) {
    public static VisitorTypeResponse fromEntity(VisitorType visitorType) {
        return new VisitorTypeResponse(
                visitorType.getId(),
                visitorType.getCode(),
                visitorType.getName(),
                visitorType.isActive()
        );
    }
}
