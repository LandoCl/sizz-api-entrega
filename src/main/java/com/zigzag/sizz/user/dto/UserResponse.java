package com.zigzag.sizz.user.dto;

import com.zigzag.sizz.user.model.Role;
import com.zigzag.sizz.user.model.User;

import java.time.Instant;
import java.util.UUID;

public record UserResponse(
        UUID id,
        String firstName,
        String lastName,
        String email,
        Role role,
        boolean isActive,
        boolean isAdminDeactivated,
        Instant createdAt
) {
    public static UserResponse fromEntity(User user) {
        return new UserResponse(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getRole(),
                user.isActive(),
                user.isAdminDeactivated(),
                user.getCreatedAt()
        );
    }
}
