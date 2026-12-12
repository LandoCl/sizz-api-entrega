package com.zigzag.sizz.portal.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PortalSectionContent(
        @NotBlank @Size(max = 120) String title,
        @NotBlank @Size(max = 400) String description,
        @Size(max = 100) List<@NotNull @Valid Question> questions
) {
    public PortalSectionContent(String title, String description) {
        this(title, description, null);
    }

    public record Question(int topic, int position, @NotBlank @Size(max = 300) String question,
                           @NotBlank @Size(max = 2000) String answer) {}
}
