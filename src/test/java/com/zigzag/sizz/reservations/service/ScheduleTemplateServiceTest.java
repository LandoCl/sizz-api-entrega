package com.zigzag.sizz.reservations.service;

import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.catalog.repository.ActivityRepository;
import com.zigzag.sizz.reservations.dto.ScheduleTemplateRequest;
import com.zigzag.sizz.reservations.dto.ScheduleTemplateResponse;
import com.zigzag.sizz.reservations.model.ScheduleTemplate;
import com.zigzag.sizz.reservations.repository.ScheduleTemplateRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ScheduleTemplateServiceTest {

    @Mock
    private ScheduleTemplateRepository templateRepository;
    @Mock
    private ActivityRepository activityRepository;

    @Mock private com.zigzag.sizz.admin.service.MuseumCapacity museumCapacity;

    @InjectMocks
    private ScheduleTemplateService templateService;

    private Activity activity;

    @BeforeEach
    void setUp() {
        activity = new Activity("Recorrido", "Desc", 60, true, Instant.now(), Instant.now(), "TEMA", 5, 80);
    }

    @Test
    void createTemplate_success() {
        UUID actId = activity.getId();
        when(museumCapacity.lockCurrent()).thenReturn(20);
        when(templateRepository.save(any(ScheduleTemplate.class))).thenAnswer(i -> i.getArgument(0));

        ScheduleTemplateRequest request = new ScheduleTemplateRequest(
                actId,
                1,
                LocalTime.of(9, 0),
                LocalTime.of(10, 0),
                20,
                true
        );

        ScheduleTemplateResponse response = templateService.createTemplate(request);

        assertThat(response).isNotNull();
        assertThat(response.dayOfWeek()).isEqualTo(1);
        assertThat(response.startTime()).isEqualTo(LocalTime.of(9, 0));
        assertThat(response.endTime()).isEqualTo(LocalTime.of(10, 0));
        assertThat(response.maxCapacity()).isEqualTo(20);
        assertThat(response.active()).isTrue();
    }

    @Test
    void createTemplate_invalidTimeRange_throwsBadRequest() {
        ScheduleTemplateRequest request = new ScheduleTemplateRequest(
                UUID.randomUUID(),
                1,
                LocalTime.of(11, 0),
                LocalTime.of(10, 0), // end before start
                20,
                true
        );

        assertThatThrownBy(() -> templateService.createTemplate(request))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("hora de fin debe ser posterior");
    }

    @Test
    void createTemplate_overlappingActiveTemplate_isRejected() {
        when(museumCapacity.lockCurrent()).thenReturn(20);
        when(templateRepository.existsByActivityIdAndDayOfWeekAndActiveTrueAndStartTimeLessThanAndEndTimeGreaterThan(
                null, 1, LocalTime.of(11, 0), LocalTime.of(9, 30))).thenReturn(true);
        ScheduleTemplateRequest request = new ScheduleTemplateRequest(activity.getId(), 1,
                LocalTime.of(9, 30), LocalTime.of(11, 0), 20, true);

        assertThatThrownBy(() -> templateService.createTemplate(request))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("se traslapa");
        verify(templateRepository, never()).save(any());
    }

    @Test
    void deactivateTemplate_marksActiveFalse() {
        UUID id = UUID.randomUUID();
        ScheduleTemplate template = new ScheduleTemplate(activity, 3, LocalTime.of(10, 0), LocalTime.of(11, 0), 20, true);
        when(templateRepository.findByIdForUpdate(id)).thenReturn(Optional.of(template));

        templateService.deactivateTemplate(id);

        assertThat(template.getActive()).isFalse();
        verify(templateRepository).save(template);
    }
}
