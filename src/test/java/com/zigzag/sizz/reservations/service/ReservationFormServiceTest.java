package com.zigzag.sizz.reservations.service;

import com.zigzag.sizz.catalog.repository.ActivityRepository;
import com.zigzag.sizz.reservations.model.ReservationForm;
import com.zigzag.sizz.reservations.model.ReservationFormVersion;
import com.zigzag.sizz.reservations.repository.ReservationFormRepository;
import com.zigzag.sizz.reservations.repository.ReservationFormVersionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationFormServiceTest {
    @Mock
    private ReservationFormRepository forms;
    @Mock
    private ReservationFormVersionRepository versions;
    @Mock
    private ActivityRepository activities;

    private ReservationFormService service;
    private ReservationForm form;
    private ReservationFormVersion publishedVersion;
    private UUID activityId;

    @BeforeEach
    void setUp() {
        service = new ReservationFormService(forms, versions, activities, JsonMapper.builder().build());
        activityId = UUID.randomUUID();
        form = new ReservationForm("Visita", activityId, null);
        form.setActive(true);
        publishedVersion = new ReservationFormVersion(form, 1, """
                [{"id":"visit","name":"Visita","sortOrder":0,"fields":[
                  {"id":"email","label":"Correo","type":"EMAIL","required":true,"sortOrder":0,
                   "options":[],"helpText":null,"minLength":null,"maxLength":320,"minValue":null,"maxValue":null},
                  {"id":"groupSize","label":"Tamaño","type":"NUMBER","required":true,"sortOrder":1,
                   "options":[],"helpText":null,"minLength":null,"maxLength":null,"minValue":1,"maxValue":50}
                ]}]
                """);
        publishedVersion.publish();
        when(forms.findByActivityIdAndActiveTrue(activityId)).thenReturn(List.of(form));
        when(versions.findFirstByFormIdAndPublishedTrueOrderByVersionNumberDesc(form.getId()))
                .thenReturn(Optional.of(publishedVersion));
    }

    @Test
    void validateAnswers_acceptsValuesMatchingPublishedFieldTypesAndRanges() {
        var result = service.validateAnswers(activityId, publishedVersion.getId(),
                Map.of("email", "visitante@example.com", "groupSize", 25));

        assertThat(result.formVersionId()).isEqualTo(publishedVersion.getId());
        assertThat(result.answersJson()).contains("visitante@example.com", "groupSize");
    }

    @Test
    void validateAnswers_rejectsMissingRequiredAndOutOfRangeValues() {
        assertThatThrownBy(() -> service.validateAnswers(activityId, publishedVersion.getId(), Map.of("email", "a@example.com")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("obligatorio");

        assertThatThrownBy(() -> service.validateAnswers(activityId, publishedVersion.getId(),
                Map.of("email", "a@example.com", "groupSize", 75)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("máximo");
    }

    @Test
    void validateAnswers_rejectsUnknownKeysAndStaleVersion() {
        assertThatThrownBy(() -> service.validateAnswers(activityId, publishedVersion.getId(),
                Map.of("email", "a@example.com", "groupSize", 5, "isAdmin", true)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("no existen");

        assertThatThrownBy(() -> service.validateAnswers(activityId, UUID.randomUUID(),
                Map.of("email", "a@example.com", "groupSize", 5)))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("versión del formulario");
    }
}