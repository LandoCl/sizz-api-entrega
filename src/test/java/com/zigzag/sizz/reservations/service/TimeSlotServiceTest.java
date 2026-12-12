package com.zigzag.sizz.reservations.service;

import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.reservations.dto.AvailabilityResponse;
import com.zigzag.sizz.reservations.dto.TimeSlotClosureRequest;
import com.zigzag.sizz.reservations.dto.TimeSlotExceptionRequest;
import com.zigzag.sizz.reservations.dto.TimeSlotUpdateRequest;
import com.zigzag.sizz.reservations.model.ScheduleTemplate;
import com.zigzag.sizz.reservations.model.TimeSlot;
import com.zigzag.sizz.reservations.repository.ScheduleTemplateRepository;
import com.zigzag.sizz.reservations.repository.TimeSlotRepository;
import com.zigzag.sizz.reservations.repository.TimeSlotAuditRepository;
import com.zigzag.sizz.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TimeSlotServiceTest {

    @Mock
    private TimeSlotRepository timeSlotRepository;
    @Mock
    private ScheduleTemplateRepository templateRepository;
    @Mock
    private TimeSlotAuditRepository auditRepository;
    @Mock
    private UserRepository userRepository;

    @Mock private com.zigzag.sizz.admin.service.MuseumCapacity museumCapacity;

    @InjectMocks
    private TimeSlotService timeSlotService;

    private Activity activity;
    private ScheduleTemplate template;

    @BeforeEach
    void setUp() {
        activity = new Activity("Recorrido", "Desc", 60, true, Instant.now(), Instant.now(), "TEMA", 5, 80);
        // Template: Tuesday (dayOfWeek = 2) 10:00 - 11:00
        template = new ScheduleTemplate(activity, 2, LocalTime.of(10, 0), LocalTime.of(11, 0), 25, true);
    }

    @Test
    void generateSlots_generatesSlotsForMatchingDaysOfWeek() {
        UUID templateId = template.getId();
        when(templateRepository.findByIdForUpdate(templateId)).thenReturn(Optional.of(template));
        when(museumCapacity.lockCurrent()).thenReturn(25);
        when(timeSlotRepository.existsByActivityIdAndSlotDateAndStartTime(any(), any(), any())).thenReturn(false);
        when(timeSlotRepository.save(any(TimeSlot.class))).thenAnswer(i -> i.getArgument(0));

        LocalDate from = LocalDate.now().plusDays(1);
        while (from.getDayOfWeek().getValue() != 2) from = from.plusDays(1);
        LocalDate to = from.plusDays(6);

        List<AvailabilityResponse> generated = timeSlotService.generateSlots(templateId, from, to);

        assertThat(generated).hasSize(1);
        assertThat(generated.get(0).slotDate()).isEqualTo(from);
        assertThat(generated.get(0).startTime()).isEqualTo(LocalTime.of(10, 0));
        assertThat(generated.get(0).maxCapacity()).isEqualTo(25);
        verify(timeSlotRepository, times(1)).save(any(TimeSlot.class));
    }

    @Test
    void generateSlots_rejectsOverlapWithExistingException() {
        UUID templateId = template.getId();
        when(templateRepository.findByIdForUpdate(templateId)).thenReturn(Optional.of(template));
        when(museumCapacity.lockCurrent()).thenReturn(25);
        when(timeSlotRepository.existsByActivityIdAndSlotDateAndStartTime(any(), any(), any())).thenReturn(false);
        LocalDate date = LocalDate.now().plusDays(1);
        while (date.getDayOfWeek().getValue() != 2) date = date.plusDays(1);
        LocalDate matchingDate = date;
        TimeSlot exception = new TimeSlot(activity, LocalTime.of(10, 30), LocalTime.of(11, 30), 10, 0,
                "AVAILABLE", Instant.now(), matchingDate);
        when(timeSlotRepository.findByActivityIdAndSlotDate(null, matchingDate)).thenReturn(List.of(exception));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> timeSlotService.generateSlots(templateId, matchingDate, matchingDate))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("se traslapa");
        verify(timeSlotRepository, never()).save(any());
    }

    @Test
    void getAvailability_filtersGeneralSlotsByDateAndStatus() {
        LocalDate date = LocalDate.now().plusDays(1);
        TimeSlot slot = new TimeSlot(null, LocalTime.of(9, 0), LocalTime.of(10, 0), 30, 5, "AVAILABLE", Instant.now(), date);

        when(timeSlotRepository.findByActivityIdAndSlotDateAndStatus(null, date, "AVAILABLE")).thenReturn(List.of(slot));

        List<AvailabilityResponse> result = timeSlotService.getAvailability(date);

        assertThat(result).hasSize(1);
        assertThat(result.get(0).activityId()).isNull();
        assertThat(result.get(0).slotsLeft()).isEqualTo(25);
        assertThat(result.get(0).status()).isEqualTo("AVAILABLE");
    }

    @Test
    void updateSlotStatus_updatesStatusCorrectly() {
        UUID slotId = UUID.randomUUID();
        TimeSlot slot = new TimeSlot(activity, LocalTime.of(9, 0), LocalTime.of(10, 0), 30, 0, "AVAILABLE", Instant.now(), LocalDate.now());

        when(timeSlotRepository.findByIdForUpdate(slotId)).thenReturn(Optional.of(slot));
        when(timeSlotRepository.save(any(TimeSlot.class))).thenAnswer(i -> i.getArgument(0));

        AvailabilityResponse response = timeSlotService.updateSlotStatus(slotId, "CLOSED");

        assertThat(response.status()).isEqualTo("CLOSED");
        assertThat(slot.getStatus()).isEqualTo("CLOSED");
    }

    @Test
    void updateSlotStatus_doesNotAllowMarkingUnfilledSlotFull() {
        UUID slotId = UUID.randomUUID();
        TimeSlot slot = new TimeSlot(activity, LocalTime.of(9, 0), LocalTime.of(10, 0), 30, 0,
                "AVAILABLE", Instant.now(), LocalDate.now().plusDays(1));
        when(timeSlotRepository.findByIdForUpdate(slotId)).thenReturn(Optional.of(slot));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> timeSlotService.updateSlotStatus(slotId, "FULL"))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("alcanzó su capacidad");
        verify(timeSlotRepository, never()).save(any());
    }

    @Test
    void updateSlotStatus_reopensClosedSlotWithRemainingCapacity() {
        UUID slotId = UUID.randomUUID();
        TimeSlot slot = new TimeSlot(activity, LocalTime.of(9, 0), LocalTime.of(10, 0), 20, 0,
                "CLOSED", Instant.now(), LocalDate.now().plusDays(1));
        when(timeSlotRepository.findByIdForUpdate(slotId)).thenReturn(Optional.of(slot));
        when(timeSlotRepository.save(any(TimeSlot.class))).thenAnswer(i -> i.getArgument(0));

        AvailabilityResponse response = timeSlotService.updateSlotStatus(slotId, "AVAILABLE", null, "Reabrir");

        assertThat(response.status()).isEqualTo("AVAILABLE");
        assertThat(slot.getReservedCount()).isZero();
        verify(auditRepository).save(any());
    }

    @Test
    void updateSlotStatus_doesNotReopenSlotWithoutCapacity() {
        UUID slotId = UUID.randomUUID();
        TimeSlot slot = new TimeSlot(activity, LocalTime.of(9, 0), LocalTime.of(10, 0), 20, 20,
                "CLOSED", Instant.now(), LocalDate.now().plusDays(1));
        when(timeSlotRepository.findByIdForUpdate(slotId)).thenReturn(Optional.of(slot));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> timeSlotService.updateSlotStatus(slotId, "AVAILABLE"))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("sin cupo disponible");
        verify(timeSlotRepository, never()).save(any());
        verify(auditRepository, never()).save(any());
    }

    @Test
    void createException_rejectsOverlappingSlot() {
        LocalDate date = LocalDate.now().plusDays(2);
        TimeSlot existing = new TimeSlot(activity, LocalTime.of(10, 0), LocalTime.of(11, 0), 20, 0,
                "AVAILABLE", Instant.now(), date);
        when(museumCapacity.lockCurrent()).thenReturn(25);
        when(timeSlotRepository.findByActivityIdAndSlotDate(null, date)).thenReturn(List.of(existing));
        TimeSlotExceptionRequest request = new TimeSlotExceptionRequest(activity.getId(), date,
                LocalTime.of(10, 30), LocalTime.of(11, 30), 10);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> timeSlotService.createException(request, null))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("traslapa");
        verify(timeSlotRepository, never()).save(any());
    }

    @Test
    void closeRange_isAtomicWhenAnySlotHasReservations() {
        LocalDate from = LocalDate.now().plusDays(3);
        TimeSlot reserved = new TimeSlot(activity, LocalTime.of(10, 0), LocalTime.of(11, 0), 20, 1,
                "AVAILABLE", Instant.now(), from);
        when(museumCapacity.lockCurrent()).thenReturn(25);
        when(timeSlotRepository.findByActivityAndSlotDateBetweenForUpdate(null, from, from))
                .thenReturn(List.of(reserved));
        TimeSlotClosureRequest request = new TimeSlotClosureRequest(activity.getId(), from, from, "Mantenimiento");

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> timeSlotService.closeRange(request, null))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("reservaciones activas");
        assertThat(reserved.getStatus()).isEqualTo("AVAILABLE");
        verify(timeSlotRepository, never()).save(any());
    }

    @Test
    void updateSlot_doesNotAcceptCustomCapacity() {
        UUID slotId = UUID.randomUUID();
        TimeSlot slot = new TimeSlot(activity, LocalTime.of(10, 0), LocalTime.of(11, 0), 20, 10,
                "AVAILABLE", Instant.now(), LocalDate.now().plusDays(1));
        when(museumCapacity.lockCurrent()).thenReturn(25);
        when(timeSlotRepository.findByIdForUpdate(slotId)).thenReturn(Optional.of(slot));
        TimeSlotUpdateRequest request = new TimeSlotUpdateRequest(null, null, 15, "Capacidad ajustada");

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> timeSlotService.updateSlot(slotId, request, null))
                .isInstanceOf(org.springframework.web.server.ResponseStatusException.class)
                .hasMessageContaining("horario extraordinario");
        verify(timeSlotRepository, never()).save(any());
    }
}
