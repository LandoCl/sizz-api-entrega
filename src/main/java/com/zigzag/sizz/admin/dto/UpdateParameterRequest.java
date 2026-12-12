package com.zigzag.sizz.admin.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateParameterRequest(@NotBlank String paramValue) {
}
