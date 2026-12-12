package com.zigzag.sizz.admin.dto;

import com.zigzag.sizz.admin.model.SystemParameter;

import java.time.Instant;
import java.util.UUID;

public record SystemParameterResponse(
        UUID id,
        String paramKey,
        String paramValue,
        String description,
        Instant updatedAt
) {
    public static SystemParameterResponse fromEntity(SystemParameter param) {
        return new SystemParameterResponse(
                param.getId(),
                param.getParamKey(),
                param.getParamValue(),
                param.getDescription(),
                param.getUpdatedAt()
        );
    }
}
