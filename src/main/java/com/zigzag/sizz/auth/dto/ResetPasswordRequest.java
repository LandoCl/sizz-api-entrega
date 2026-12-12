package com.zigzag.sizz.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(
        @NotBlank(message = "El correo electronico es obligatorio")
        @Email(message = "El formato de correo no es valido") String email,
        @NotBlank(message = "El codigo de verificacion es obligatorio")
        @Size(min = 6, max = 6, message = "El codigo debe tener exactamente 6 digitos") String code,
        @NotBlank(message = "La nueva contraseña es obligatoria")
        @Size(min = 8, message = "La nueva contraseña debe tener al menos 8 caracteres") String newPassword
) {
}
