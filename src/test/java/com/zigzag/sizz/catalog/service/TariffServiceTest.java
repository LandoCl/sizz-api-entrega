package com.zigzag.sizz.catalog.service;

import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Optional;
import java.util.UUID;
import java.time.Instant;
import java.time.LocalDate;
import com.zigzag.sizz.admin.service.MuseumCapacity;
import com.zigzag.sizz.auth.exception.ApiExceptionHandler;
import com.zigzag.sizz.catalog.controller.CatalogController;
import com.zigzag.sizz.catalog.dto.TariffRequest;
import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.catalog.model.Tariff;
import com.zigzag.sizz.catalog.model.VisitorType;
import com.zigzag.sizz.catalog.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class TariffServiceTest {
    @Test
    void generalTariffRequiresVisitorType() {
        var service = new TariffService(mock(MuseumCapacity.class), mock(TariffRepository.class),
                mock(ActivityRepository.class), mock(VisitorTypeRepository.class));
        var error = org.junit.jupiter.api.Assertions.assertThrows(
                org.springframework.web.server.ResponseStatusException.class,
                () -> service.createTariff(new TariffRequest(null, null, 20, LocalDate.of(2027, 1, 1), null)));
        org.junit.jupiter.api.Assertions.assertEquals(org.springframework.http.HttpStatus.BAD_REQUEST, error.getStatusCode());
    }

    @Test
    void generalTariffsIgnoreLocalCapacityAndFollowTheMuseumParameter() {
        var capacity = mock(MuseumCapacity.class);
        var visitors = mock(VisitorTypeRepository.class);
        var tariffs = mock(TariffRepository.class);
        var visitor = new VisitorType("ADULTO", "Adulto", true);
        when(visitors.findByIdForUpdate(visitor.getId())).thenReturn(Optional.of(visitor));
        when(capacity.lockCurrent()).thenReturn(75);
        when(capacity.current()).thenReturn(90);
        when(tariffs.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        var service = new TariffService(capacity, tariffs, mock(ActivityRepository.class), visitors);
        var request = new TariffRequest(null, visitor.getId(), 10, LocalDate.of(2027, 1, 1), null,
                false, "Entrada", null, null, 40, 20, null, null, false);
        var created = service.createTariff(request);
        assertEquals(75, created.totalCapacity());
        assertEquals(75, created.maxPerSale());

        var saved = org.mockito.ArgumentCaptor.forClass(Tariff.class);
        verify(tariffs).save(saved.capture());
        when(tariffs.findById(created.id())).thenReturn(Optional.of(saved.getValue()));
        assertNull(saved.getValue().getTotalCapacity());
        assertNull(saved.getValue().getMaxPerSale());
        assertEquals(90, service.getById(created.id()).totalCapacity());
        assertEquals(90, service.getById(created.id()).maxPerSale());
    }

    @Test
    void createAndUpdateReturnHttpConflictForOverlappingTariffs() throws Exception {
        var activities = mock(ActivityRepository.class);
        var visitors = mock(VisitorTypeRepository.class);
        var tariffs = mock(TariffRepository.class);
        var visitor = new VisitorType("ADULTO", "Adulto", true);
        var id = visitor.getId();
        when(visitors.findByIdForUpdate(id)).thenReturn(Optional.of(visitor));
        when(tariffs.findByIdForUpdate(id)).thenReturn(Optional.of(mock(Tariff.class)));
        when(tariffs.existsOverlap(isNull(), eq(visitor), any(), any(), any())).thenReturn(true);
        var service = new TariffService(mock(MuseumCapacity.class), tariffs, activities, visitors);
        var mvc = MockMvcBuilders.standaloneSetup(new CatalogController(mock(ActivityService.class), mock(VisitorTypeService.class), service))
                .setControllerAdvice(new ApiExceptionHandler()).build();
        var body = """
                {"visitorTypeId":"%s","price":10,"validFrom":"2027-01-01"}
                """.formatted(id);
        mvc.perform(post("/api/catalog/tariffs").contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isConflict());
        mvc.perform(put("/api/catalog/tariffs/" + id).contentType(MediaType.APPLICATION_JSON).content(body)).andExpect(status().isConflict());
        verify(tariffs, never()).save(any());
    }

    @Test
    void editingAnInactiveTariffPreservesItsStatusAndActivationChecksOverlap() throws Exception {
        var activities = mock(ActivityRepository.class);
        var visitors = mock(VisitorTypeRepository.class);
        var tariffs = mock(TariffRepository.class);
        var activity = mock(Activity.class);
        var visitor = mock(VisitorType.class);
        var activityId = UUID.randomUUID();
        var visitorId = UUID.randomUUID();
        var from = LocalDate.of(2027, 1, 1);
        var tariff = new Tariff(activity, visitor, 10, from, null, false, Instant.now());
        when(activity.getId()).thenReturn(activityId);
        when(activities.findByIdForUpdate(activityId)).thenReturn(Optional.of(activity));
        when(visitors.findById(visitorId)).thenReturn(Optional.of(visitor));
        when(tariffs.findByIdForUpdate(tariff.getId())).thenReturn(Optional.of(tariff));
        when(tariffs.existsOverlap(activity, visitor, from, null, tariff.getId())).thenReturn(true, false);
        var service = new TariffService(mock(MuseumCapacity.class), tariffs, activities, visitors);
        var mvc = MockMvcBuilders.standaloneSetup(new CatalogController(mock(ActivityService.class), mock(VisitorTypeService.class), service))
                .setControllerAdvice(new ApiExceptionHandler()).build();

        var edited = service.updateTariffPreservingStatus(tariff.getId(), new TariffRequest(activityId, visitorId, 20, from, null));
        assertFalse(edited.active());
        verify(tariffs, never()).existsOverlap(any(), any(), any(), any(), any());

        var activationUrl = "/api/catalog/tariffs/" + tariff.getId() + "/activate";
        mvc.perform(put(activationUrl)).andExpect(status().isConflict());
        assertFalse(tariff.isActive());
        mvc.perform(put(activationUrl)).andExpect(status().isOk());
        assertTrue(tariff.isActive());
    }
}
