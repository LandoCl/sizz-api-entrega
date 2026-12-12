package com.zigzag.sizz.admin.dto;

import com.zigzag.sizz.admin.model.AppRole;

import java.util.UUID;

public record AppRoleResponse(
        UUID id,
        String code,
        String name,
        String description,
        boolean active
) {
    public static AppRoleResponse fromEntity(AppRole appRole) {
        return new AppRoleResponse(
                appRole.getId(),
                appRole.getCode(),
                appRole.getName(),
                appRole.getDescription(),
                appRole.isActive()
        );
    }
}
