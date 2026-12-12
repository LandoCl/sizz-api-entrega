package com.zigzag.sizz.portal.service;

import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.catalog.model.Tariff;
import com.zigzag.sizz.catalog.model.VisitorType;
import com.zigzag.sizz.catalog.repository.ActivityRepository;
import com.zigzag.sizz.catalog.repository.TariffRepository;
import com.zigzag.sizz.portal.dto.AvailabilityResponse;
import com.zigzag.sizz.portal.dto.PublicActivityResponse;
import com.zigzag.sizz.reservations.model.TimeSlot;
import com.zigzag.sizz.reservations.repository.TimeSlotRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicServiceTest {

    @Mock
    private ActivityRepository activityRepository;

    @Mock
    private TariffRepository tariffRepository;

    @Mock
    private TimeSlotRepository timeSlotRepository;

    @InjectMocks
    private PublicService publicService;

    private Activity activity;
    private VisitorType visitorType;

    @BeforeEach
    void setUp() {
        activity = new Activity("Recorrido Astronomía", "Observación de estrellas", 60, true, Instant.now(), Instant.now(), "Astronomía", 6, 99);
        visitorType = new VisitorType("ADULTO", "Adulto", true);
    }

    @Test
    void getPublicActivities_publishesOnlyCurrentlyValidTariffsIncludingInclusiveBoundaries() {
        LocalDate today = LocalDate.now(ZoneId.of("America/Mexico_City"));
        activity.setStatus("PUBLISHED");

        Tariff expiredTariff = new Tariff(activity, visitorType, 1000, today.minusDays(10), today.minusDays(1), true, Instant.now());
        Tariff activeTariff = new Tariff(activity, visitorType, 3000, today, today, true, Instant.now());
        Tariff futureTariff = new Tariff(activity, visitorType, 2000, today.plusDays(1), today.plusDays(10), true, Instant.now());
        Tariff openEndedTariff = new Tariff(activity, visitorType, 4000, today.minusDays(5), null, true, Instant.now());

        when(activityRepository.findByActiveTrueOrderByCatalogOrderAscIdAsc()).thenReturn(List.of(activity));
        when(tariffRepository.findByActivityAndActiveTrue(activity))
                .thenReturn(List.of(expiredTariff, activeTariff, futureTariff, openEndedTariff));

        List<PublicActivityResponse> responses = publicService.getPublicActivities();

        assertThat(responses).hasSize(1);
        PublicActivityResponse actResponse = responses.get(0);
        assertThat(actResponse.statusLabel()).isEqualTo("Publicada");
        assertThat(actResponse.tariffs()).hasSize(2);
        assertThat(actResponse.tariffs())
                .extracting("price")
                .containsExactly(3000, 4000);
    }

    @Test
    void getPublicActivities_excludesNonPublishedActivities() {
        Activity draftActivity = new Activity("Actividad Borrador", "No publicada", 30, true, Instant.now(), Instant.now(), "General", null, null);
        draftActivity.setStatus("DRAFT");

        Activity inactiveActivity = new Activity("Actividad Inactiva", "Estado inactivo", 30, true, Instant.now(), Instant.now(), "General", null, null);
        inactiveActivity.setStatus("INACTIVE");

        when(activityRepository.findByActiveTrueOrderByCatalogOrderAscIdAsc()).thenReturn(List.of(draftActivity, inactiveActivity));

        List<PublicActivityResponse> responses = publicService.getPublicActivities();

        assertThat(responses).isEmpty();
    }

    @Test
    void getAvailability_returnsMappedAvailableTimeSlots() {
        UUID activityId = UUID.randomUUID();
        LocalDate date = LocalDate.now().plusDays(1);

        TimeSlot slot1 = new TimeSlot(activity, LocalTime.of(10, 0), LocalTime.of(11, 0), 20, 5, "AVAILABLE", Instant.now(), date);

        when(timeSlotRepository.findByActivityIdAndSlotDateAndStatus(null, date, "AVAILABLE"))
                .thenReturn(List.of(slot1));

        List<AvailabilityResponse> availability = publicService.getAvailability(activityId, date);

        assertThat(availability).hasSize(1);
        AvailabilityResponse response = availability.get(0);
        assertThat(response.startTime()).isEqualTo(LocalTime.of(10, 0));
        assertThat(response.endTime()).isEqualTo(LocalTime.of(11, 0));
        assertThat(response.maxCapacity()).isEqualTo(20);
        assertThat(response.reservedCount()).isEqualTo(5);
        assertThat(response.slotsLeft()).isEqualTo(15);
        assertThat(response.status()).isEqualTo("AVAILABLE");
    }
}
