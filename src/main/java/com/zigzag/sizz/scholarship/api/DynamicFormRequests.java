package com.zigzag.sizz.scholarship.api;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.FormFieldType;
import com.zigzag.sizz.scholarship.model.AllowedFileType;
import com.zigzag.sizz.scholarship.model.FormPurpose;
import com.zigzag.sizz.scholarship.model.ApplicationType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class DynamicFormRequests {
    private DynamicFormRequests() {}

    public record Create(@NotBlank @Size(max = 160) String name,
                         @NotNull FormPurpose purpose,
                         @NotEmpty List<@Valid Field> fields) {}

    public record NewVersion(@NotEmpty List<@Valid Field> fields) {}

    public record Field(@NotBlank @Pattern(regexp = "[A-Za-z][A-Za-z0-9_-]{0,63}") String key,
                        @NotBlank @Size(max = 160) String label,
                        @Size(max = 500) String helpText,
                        @NotNull FormFieldType type,
                        boolean required,
                        @Min(0) int sortOrder,
                        @Min(0) @Max(10000) Integer minLength,
                        @Min(1) @Max(10000) Integer maxLength,
                        BigDecimal minValue,
                        BigDecimal maxValue,
                        @Positive @Max(20971520) Long maxFileBytes,
                        List<AllowedFileType> allowedFileTypes,
                        Object correctAnswer,
                        @Positive @Max(1000) BigDecimal scoreWeight,
                        List<@Valid Option> options) {}

    public record Option(@NotBlank @Size(max = 160) String value,
                         @NotBlank @Size(max = 160) String label) {}

    public record Assign(@NotNull UUID formVersionId, ApplicationType applicationType) {}
}
