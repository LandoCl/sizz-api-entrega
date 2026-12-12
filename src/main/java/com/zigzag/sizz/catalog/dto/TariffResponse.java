package com.zigzag.sizz.catalog.dto;

import com.zigzag.sizz.catalog.model.Tariff;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record TariffResponse(
        UUID id,
        UUID activityId,
        String activityName,
        UUID visitorTypeId,
        String visitorTypeName,
        Integer price,
        LocalDate validFrom,
        LocalDate validUntil,
        boolean active,
        Instant createdAt,
        boolean seasonSpecial,
        String ticketName,
        String internalCode,
        String description,
        Integer totalCapacity,
        Integer maxPerSale,
        LocalDate saleStartsOn,
        LocalDate saleEndsOn,
        boolean includesGeneralExperiences
) {
    public static TariffResponse fromEntity(Tariff tariff, Integer museumCapacity) {
        return new TariffResponse(
                tariff.getId(),
                tariff.getActivity() == null ? null : tariff.getActivity().getId(),
                tariff.getActivityName(),
                tariff.getVisitorType() == null ? null : tariff.getVisitorType().getId(),
                tariff.getVisitorTypeName(),
                tariff.getPrice(),
                tariff.getValidFrom(),
                tariff.getValidUntil(),
                tariff.isActive(),
                tariff.getCreatedAt(),
                tariff.isSeasonSpecial(),
                tariff.getTicketName(),
                tariff.getInternalCode(),
                tariff.getDescription(),
                tariff.usesMuseumCapacity() ? museumCapacity : tariff.getTotalCapacity(),
                tariff.usesMuseumCapacity() ? museumCapacity : tariff.getMaxPerSale(),
                tariff.getSaleStartsOn(),
                tariff.getSaleEndsOn(),
                tariff.isIncludesGeneralExperiences()
        );
    }
}
