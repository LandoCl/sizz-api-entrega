package com.zigzag.sizz.events.dto;

import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.events.model.EventFormFieldType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

// id null = pregunta nueva; si trae id, se actualiza esa pregunta
public record EventFormField(
        UUID id,
        @NotBlank @Size(max = 200) String label,
        @NotNull EventFormFieldType type,
        boolean required,
        @Size(max = 50) List<@NotBlank @Size(max = 200) String> options,
        @Size(max = 500) String helpText,
        @Positive Integer maxLength
) {
}
