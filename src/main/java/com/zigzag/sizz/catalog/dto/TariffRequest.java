package com.zigzag.sizz.catalog.dto;

import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.UUID;

public record TariffRequest(
        UUID activityId,
        UUID visitorTypeId,
        @NotNull @Min(0) @JsonDeserialize(using = IntegerPesosDeserializer.class) Integer price,
        @NotNull LocalDate validFrom,
        LocalDate validUntil,
        Boolean seasonSpecial,
        @Size(max = 160) String ticketName,
        @Size(max = 40) String internalCode,
        @Size(max = 500) String description,
        @Min(1) Integer totalCapacity,
        @Min(1) Integer maxPerSale,
        LocalDate saleStartsOn,
        LocalDate saleEndsOn,
        Boolean includesGeneralExperiences
) {
    public TariffRequest(UUID activityId, UUID visitorTypeId, Integer price, LocalDate validFrom, LocalDate validUntil) {
        this(activityId, visitorTypeId, price, validFrom, validUntil, null, null, null, null, null, null, null, null, null);
    }
}
