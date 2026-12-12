package com.zigzag.sizz.events.dto;

import java.util.Map;
import java.util.UUID;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// Los límites coinciden con las columnas de la tabla participant
public record RegistrationRequest(
        @NotBlank @Size(max = 300) String name,
        @NotBlank @Email @Size(max = 320) String email,
        @Size(max = 20) String phone,
        @AssertTrue(message = "Debes aceptar el aviso de privacidad.") boolean privacyAccepted,
        Map<UUID, Object> answers
) {
}