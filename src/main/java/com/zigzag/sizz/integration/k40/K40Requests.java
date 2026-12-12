package com.zigzag.sizz.integration.k40;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class K40Requests {
    private K40Requests() {}

    public record Enrollment(@NotNull @Pattern(regexp = "[0-9]+") @Size(max = 20) String terminalUserId) {}

    public record DailyPunches(@NotNull @Pattern(regexp = "[0-9]+") @Size(max = 20) String terminalUserId,
                               @NotNull LocalDate date,
                               @NotNull @Size(max = 100) List<@NotNull LocalTime> punches) {}

    public record IncidentResolution(LocalTime exitTime, @NotBlank @Size(max = 1000) String explanation) {}
}
