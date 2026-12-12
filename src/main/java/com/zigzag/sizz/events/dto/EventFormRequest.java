package com.zigzag.sizz.events.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record EventFormRequest(@NotNull @Size(max = 30) List<@NotNull @Valid EventFormField> fields) {
}