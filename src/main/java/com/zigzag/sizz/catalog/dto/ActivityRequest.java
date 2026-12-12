package com.zigzag.sizz.catalog.dto;

import jakarta.validation.constraints.*;

public record ActivityRequest(
        @NotBlank @Size(max = 150) String name,
        @Size(max = 1000) String description,
        @Positive int duration,
        @NotBlank @Pattern(regexp = "FISICA|ASTRONOMIA|OPTICA|INFANTIL|AMBIENTE|TECNOLOGIA", message = "El tema debe ser uno de los permitidos")
        String topic,
        @PositiveOrZero Integer minAge,
        @PositiveOrZero Integer maxAge,
        @Positive Integer maxCapacity,
        @Size(max = 100) String location,
        @Size(max = 50) String targetAudience,
        @Pattern(regexp = "DRAFT|PUBLISHED|INACTIVE|REVIEW", message = "Estado inválido")
        String status,
        Integer catalogOrder,
        @Pattern(regexp = "^#([A-Fa-f0-9]{6}|[A-Fa-f0-9]{3})$", message = "Formato de color hexadecimal inválido")
        String color,
        @Size(max = 50) String tag,
        Boolean showInCatalog,
        Boolean isReservable
) {
}
