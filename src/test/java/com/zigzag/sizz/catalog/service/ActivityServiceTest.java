package com.zigzag.sizz.catalog.service;

import com.zigzag.sizz.catalog.dto.ActivityRequest;
import com.zigzag.sizz.catalog.dto.ActivityResponse;
import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.catalog.repository.ActivityRepository;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ActivityServiceTest {

    @Mock
    private ActivityRepository activityRepository;

    @InjectMocks
    private ActivityService activityService;

    private Validator validator;

    @BeforeEach
    void setUp() {
        validator = Validation.buildDefaultValidatorFactory().getValidator();
    }

    @Test
    void publishingPreservesActivityMetadata() {
        Activity activity = new Activity("Planetario", "Visita guiada", 50, true,
                Instant.now(), Instant.now(), "ASTRONOMIA", 6, 15, 30, "Sala principal",
                "Familiar", "DRAFT", 2, "#4F46E5", null, true, true);
        when(activityRepository.findByIdForUpdate(activity.getId())).thenReturn(Optional.of(activity));

        ActivityResponse result = activityService.updateStatus(activity.getId(), "PUBLISHED");

        assertThat(result.status()).isEqualTo("PUBLISHED");
        assertThat(result.minAge()).isEqualTo(6);
        assertThat(result.maxAge()).isEqualTo(15);
        assertThat(result.color()).isEqualTo("#4F46E5");
        assertThat(result.catalogOrder()).isEqualTo(2);
    }

    @Test
    void createActivity_withAllFields_persistsCorrectly() {
        ActivityRequest request = new ActivityRequest(
                "Planetario Digital",
                "Viaje por el cosmos",
                50,
                "ASTRONOMIA",
                6,
                99,
                30,
                "Sala de Astronomía",
                "FAMILIAR",
                "PUBLISHED",
                2,
                "#4F46E5",
                "DESTACADO",
                true,
                true
        );

        when(activityRepository.save(any(Activity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ActivityResponse response = activityService.createActivity(request);

        assertThat(response).isNotNull();
        assertThat(response.name()).isEqualTo("Planetario Digital");
        assertThat(response.description()).isEqualTo("Viaje por el cosmos");
        assertThat(response.duration()).isEqualTo(50);
        assertThat(response.topic()).isEqualTo("ASTRONOMIA");
        assertThat(response.minAge()).isEqualTo(6);
        assertThat(response.maxAge()).isEqualTo(99);
        assertThat(response.maxCapacity()).isEqualTo(30);
        assertThat(response.location()).isEqualTo("Sala de Astronomía");
        assertThat(response.targetAudience()).isEqualTo("FAMILIAR");
        assertThat(response.status()).isEqualTo("PUBLISHED");
        assertThat(response.catalogOrder()).isEqualTo(2);
        assertThat(response.color()).isEqualTo("#4F46E5");
        assertThat(response.tag()).isEqualTo("DESTACADO");
        assertThat(response.showInCatalog()).isTrue();
        assertThat(response.isReservable()).isTrue();
        assertThat(response.active()).isTrue();

        ArgumentCaptor<Activity> captor = ArgumentCaptor.forClass(Activity.class);
        verify(activityRepository).save(captor.capture());
        Activity saved = captor.getValue();
        assertThat(saved.getName()).isEqualTo("Planetario Digital");
        assertThat(saved.getStatus()).isEqualTo("PUBLISHED");
        assertThat(saved.getCatalogOrder()).isEqualTo(2);
    }

    @Test
    void createActivity_withNullDefaults_appliesDefaultValues() {
        ActivityRequest request = new ActivityRequest(
                "Taller de Óptica",
                "Experimentos con luz",
                45,
                "OPTICA",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null
        );

        when(activityRepository.save(any(Activity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ActivityResponse response = activityService.createActivity(request);

        assertThat(response.status()).isEqualTo("DRAFT");
        assertThat(response.catalogOrder()).isEqualTo(0);
        assertThat(response.showInCatalog()).isTrue();
        assertThat(response.isReservable()).isTrue();
        assertThat(response.maxCapacity()).isNull();
        assertThat(response.location()).isNull();
        assertThat(response.targetAudience()).isNull();
        assertThat(response.color()).isNull();
        assertThat(response.tag()).isNull();
    }

    @Test
    void updateActivity_updatesAllFieldsAndSetsUpdatedAt() {
        UUID id = UUID.randomUUID();
        Activity activity = new Activity(
                "Antiguo Nombre",
                "Antigua Descripcion",
                30,
                true,
                Instant.now().minusSeconds(3600),
                Instant.now().minusSeconds(3600),
                "FISICA",
                5,
                15,
                20,
                "Sala A",
                "INFANTIL",
                "DRAFT",
                1,
                "#111111",
                "ANTIGUO",
                false,
                false
        );

        when(activityRepository.findByIdForUpdate(id)).thenReturn(Optional.of(activity));

        ActivityRequest updateRequest = new ActivityRequest(
                "Nuevo Nombre",
                "Nueva Descripcion",
                60,
                "TECNOLOGIA",
                10,
                20,
                25,
                "Sala Robótica",
                "GENERAL",
                "PUBLISHED",
                5,
                "#22C55E",
                "NUEVO",
                true,
                true
        );

        ActivityResponse response = activityService.updateActivity(id, updateRequest);

        assertThat(response.name()).isEqualTo("Nuevo Nombre");
        assertThat(response.description()).isEqualTo("Nueva Descripcion");
        assertThat(response.duration()).isEqualTo(60);
        assertThat(response.topic()).isEqualTo("TECNOLOGIA");
        assertThat(response.minAge()).isEqualTo(10);
        assertThat(response.maxAge()).isEqualTo(20);
        assertThat(response.maxCapacity()).isEqualTo(25);
        assertThat(response.location()).isEqualTo("Sala Robótica");
        assertThat(response.targetAudience()).isEqualTo("GENERAL");
        assertThat(response.status()).isEqualTo("PUBLISHED");
        assertThat(response.catalogOrder()).isEqualTo(5);
        assertThat(response.color()).isEqualTo("#22C55E");
        assertThat(response.tag()).isEqualTo("NUEVO");
        assertThat(response.showInCatalog()).isTrue();
        assertThat(response.isReservable()).isTrue();
    }

    @Test
    void getAllActivities_returnsOrderedByCatalogOrder() {
        Activity act1 = new Activity("Act 1", "Desc", 30, true, Instant.now(), Instant.now(), "FISICA", null, null, null, null, null, "PUBLISHED", 1, null, null, true, true);
        Activity act2 = new Activity("Act 2", "Desc", 45, true, Instant.now(), Instant.now(), "OPTICA", null, null, null, null, null, "PUBLISHED", 2, null, null, true, true);

        when(activityRepository.findByActiveTrueOrderByCatalogOrderAscIdAsc()).thenReturn(List.of(act1, act2));

        List<ActivityResponse> list = activityService.getAllActivities();

        assertThat(list).hasSize(2);
        assertThat(list.get(0).catalogOrder()).isEqualTo(1);
        assertThat(list.get(1).catalogOrder()).isEqualTo(2);
        verify(activityRepository).findByActiveTrueOrderByCatalogOrderAscIdAsc();
    }

    @Test
    void deactivate_marksActivityInactive() {
        UUID id = UUID.randomUUID();
        Activity activity = new Activity("Act", "Desc", 30, true, Instant.now(), Instant.now(), "FISICA", null, null);
        when(activityRepository.findByIdForUpdate(id)).thenReturn(Optional.of(activity));

        activityService.deactivate(id);

        assertThat(activity.isActive()).isFalse();
    }

    @Test
    void validation_rejectsInvalidStatusAndColorAndNegativeCapacity() {
        ActivityRequest invalidRequest = new ActivityRequest(
                "Nombre",
                "Desc",
                30,
                "FISICA",
                0,
                10,
                -5, // invalid positive
                "Sala",
                "Publico",
                "INVALID_STATUS", // invalid pattern
                1,
                "not-a-color", // invalid hex color
                "Tag",
                true,
                true
        );

        var violations = validator.validate(invalidRequest);
        assertThat(violations).isNotEmpty();
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("maxCapacity"));
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("status"));
        assertThat(violations).anyMatch(v -> v.getPropertyPath().toString().equals("color"));
    }

    @Test
    void validation_acceptsValidHexColors() {
        ActivityRequest valid6Hex = new ActivityRequest(
                "Nombre", "Desc", 30, "FISICA", null, null, 10, null, null, "DRAFT", 0, "#4F46E5", null, true, true
        );
        assertThat(validator.validate(valid6Hex)).isEmpty();

        ActivityRequest valid3Hex = new ActivityRequest(
                "Nombre", "Desc", 30, "FISICA", null, null, 10, null, null, "DRAFT", 0, "#FFF", null, true, true
        );
        assertThat(validator.validate(valid3Hex)).isEmpty();
    }
}
