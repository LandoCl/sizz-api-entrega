package com.zigzag.sizz.user.dto;

import com.zigzag.sizz.user.model.Role;
import jakarta.validation.constraints.NotNull;

public record UpdateRoleRequest(@NotNull Role role) {}
