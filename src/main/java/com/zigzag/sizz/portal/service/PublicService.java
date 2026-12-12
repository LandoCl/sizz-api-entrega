package com.zigzag.sizz.portal.service;

import com.zigzag.sizz.catalog.model.Tariff;
import com.zigzag.sizz.catalog.repository.ActivityRepository;
import com.zigzag.sizz.catalog.repository.TariffRepository;
import com.zigzag.sizz.portal.dto.AvailabilityResponse;
import com.zigzag.sizz.portal.dto.PublicActivityResponse;
import com.zigzag.sizz.portal.dto.PublicTariffResponse;
import com.zigzag.sizz.reservations.repository.TimeSlotRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Service
public class PublicService {
    private final ActivityRepository activityRepository;
    private final TariffRepository tariffRepository;
    private final TimeSlotRepository timeSlotRepository;

    public PublicService(ActivityRepository activityRepository, TariffRepository tariffRepository, TimeSlotRepository timeSlotRepository) {
        this.activityRepository = activityRepository;
        this.tariffRepository = tariffRepository;
        this.timeSlotRepository = timeSlotRepository;
    }

    @Transactional(readOnly = true)
    public List<PublicActivityResponse> getPublicActivities() {
        LocalDate today = LocalDate.now(ZoneId.of("America/Mexico_City"));
        List<PublicTariffResponse> generalTariffs = tariffRepository.findByActivityIsNullAndActiveTrue()
                .stream().filter(tariff -> isPublicTariff(tariff, today)).map(this::toPublicTariff).toList();
        return activityRepository.findByActiveTrueOrderByCatalogOrderAscIdAsc().stream()
                // Tarea 12: Excluir actividades ocultas del catálogo público
                .filter(activity -> "PUBLISHED".equals(activity.getStatus()) && activity.isShowInCatalog())
                .map(activity -> {
                    var specificTariffs = tariffRepository.findByActivityAndActiveTrue(activity)
                            .stream().filter(tariff -> isPublicTariff(tariff, today)).map(this::toPublicTariff);
                    List<PublicTariffResponse> tariffs = Stream.concat(specificTariffs, generalTariffs.stream()).toList();
                    return new PublicActivityResponse(
                            activity.getId(),
                            activity.getName(),
                            activity.getDescription(),
                            activity.getDuration(),
                            activity.getTopic(),
                            activity.getMinAge(),
                            activity.getMaxAge(),
                            mapStatusLabel(activity.getStatus()),
                            tariffs
                    );
                }).toList();
    }

    private boolean isPublicTariff(Tariff tariff, LocalDate today) {
        return tariff.isOnSale(today)
                && (tariff.isSeasonSpecial() || !tariff.getValidFrom().isAfter(today))
                && (tariff.getValidUntil() == null || !tariff.getValidUntil().isBefore(today))
                && (tariff.getTotalCapacity() == null
                    || tariffRepository.countSoldTickets(tariff.getId()) < tariff.getTotalCapacity());
    }

    private PublicTariffResponse toPublicTariff(Tariff tariff) {
        return new PublicTariffResponse(tariff.getVisitorTypeName(), tariff.getPrice(), tariff.getId(),
                tariff.getTicketName(), tariff.getValidFrom(), tariff.getValidUntil());
    }

    private String mapStatusLabel(String status) {
        return switch (status) {
            case "PUBLISHED" -> "Publicada";
            case "DRAFT" -> "Borrador";
            case "INACTIVE" -> "Inactiva";
            default -> status;
        };
    }
    @Transactional(readOnly = true)
    public List<AvailabilityResponse> getAvailability(UUID activityId, LocalDate date) {
        return timeSlotRepository.findByActivityIdAndSlotDateAndStatus(null, date, "AVAILABLE")
                .stream().map(timeSlot -> new AvailabilityResponse(
                        timeSlot.getId(),
                        timeSlot.getSlotDate(),
                        timeSlot.getStartTime(),
                        timeSlot.getEndTime(),
                        timeSlot.getMaxCapacity(),
                        timeSlot.getReservedCount(),
                        Math.max(0, timeSlot.getMaxCapacity() - timeSlot.getReservedCount()),
                        timeSlot.getStatus()
                )).toList();
    }

}
