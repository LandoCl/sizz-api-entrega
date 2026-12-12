package com.zigzag.sizz.admin.dto;

import com.zigzag.sizz.user.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

public record UpdateAdminUserRequest(
        @Size(max = 100, message = "El nombre no puede exceder 100 caracteres")
        String firstName,

        @Size(max = 100, message = "Los apellidos no pueden exceder 100 caracteres")
        String lastName,

        @Email(message = "El formato de correo no es válido")
        @Size(max = 320, message = "El correo no puede exceder 320 caracteres")
        String email,

        Role role,

        Boolean isActive
) {}
