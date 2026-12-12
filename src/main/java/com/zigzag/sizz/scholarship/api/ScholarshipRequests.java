package com.zigzag.sizz.scholarship.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import com.zigzag.sizz.scholarship.model.ApplicationType;
import com.zigzag.sizz.scholarship.model.CallStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class ScholarshipRequests {
    private ScholarshipRequests() {}

    public record Active(@NotNull Boolean active) {}

    @Schema(name = "CreatePeriodRequest")
    public record Period(@NotBlank @Size(max = 120) String name,
                         @NotNull @Schema(description = "Inicio del periodo semestral de la beca") LocalDate startDate,
                         @NotNull @Schema(description = "Fin del periodo semestral de la beca") LocalDate endDate) {}

    @Schema(name = "CategoryRequest")
    public record Category(@NotBlank @Size(max = 40) String code,
                           @NotBlank @Size(max = 100) String name,
                           @NotNull @DecimalMin("0.00") BigDecimal monthlyAmount,
                           @NotNull @DecimalMin(value = "0.01") BigDecimal monthlyHours,
                           Boolean active) {}

    @Schema(name = "CreateCallRequest")
    public record Call(@NotNull UUID periodId, @NotBlank @Size(max = 200) String name,
                       @NotNull @Schema(description = "Fecha en que abre el registro de esta convocatoria") LocalDate opensOn,
                       @NotNull @Schema(description = "Fecha de cierre del registro y limite de correcciones documentales") LocalDate closesOn,
                       @Positive int durationMonths, @NotNull @DecimalMin("0.00") BigDecimal totalBudget,
                       @NotEmpty Set<ApplicationType> applicationTypes, @NotEmpty Set<UUID> categoryIds) {}

    public record UpdateCall(@NotBlank @Size(max = 200) String name, @NotNull LocalDate opensOn,
                             @NotNull LocalDate closesOn, @Positive int durationMonths,
                             @NotNull @DecimalMin("0.00") BigDecimal totalBudget,
                             @Size(min = 1) Set<@NotNull ApplicationType> applicationTypes, @Size(min = 1) Set<@NotNull UUID> categoryIds) {}

    @Schema(name = "CallStatusRequest")
    public record Status(@NotNull CallStatus status) {}

    @Schema(name = "AwardGrantRequest")
    public record Grant(@NotNull UUID studentId, @NotNull UUID categoryId) {}

    public record MonthlyEstimate(@Min(1) int monthNumber, @NotNull @DecimalMin("0.0") BigDecimal workedHours) {}
}
