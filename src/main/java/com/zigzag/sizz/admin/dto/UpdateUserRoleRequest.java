package com.zigzag.sizz.admin.dto;

import jakarta.validation.constraints.NotBlank;

import java.util.UUID;

public record UpdateUserRoleRequest(@NotBlank UUID userId, @NotBlank String role) {

}
