package com.zigzag.sizz.catalog.controller;

import com.zigzag.sizz.catalog.dto.*;
import com.zigzag.sizz.catalog.service.ActivityService;
import com.zigzag.sizz.catalog.service.TariffService;
import com.zigzag.sizz.catalog.service.VisitorTypeService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;
//API
@RestController
@RequestMapping("/api/catalog")
public class CatalogController {

    private final ActivityService activityService;
    private final VisitorTypeService visitorTypeService;
    private final TariffService tariffService;

    public CatalogController(ActivityService activityService,
                              VisitorTypeService visitorTypeService,
                              TariffService tariffService) {
        this.activityService = activityService;
        this.visitorTypeService = visitorTypeService;
        this.tariffService = tariffService;
    }

    // ── Activities ────────────────────────────────────────────────────────────

    @GetMapping("/activities")
    public List<ActivityResponse> getActivities() {
        return activityService.getAllActivities();
    }

    @GetMapping("/activities/{id}")
    public ActivityResponse getActivityById(@PathVariable UUID id) {
        return activityService.getActivityById(id);
    }

    @PostMapping("/activities")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public ActivityResponse createActivity(@Valid @RequestBody ActivityRequest request) {
        return activityService.createActivity(request);
    }

    @PutMapping("/activities/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ActivityResponse updateActivity(@PathVariable UUID id,
                                           @Valid @RequestBody ActivityRequest request) {
        return activityService.updateActivity(id, request);
    }

    public record ActivityOrderRequest(@NotEmpty List<@NotNull UUID> ids) {}

    @PutMapping("/activities/order")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void updateActivityOrder(@Valid @RequestBody ActivityOrderRequest request) {
        activityService.reorderActivities(request.ids());
    }

    public record ActivityStatusRequest(
            @jakarta.validation.constraints.NotNull
            @jakarta.validation.constraints.Pattern(regexp = "DRAFT|PUBLISHED|INACTIVE|REVIEW")
            String status
    ) {}

    @PatchMapping("/activities/{id}/status")
    @PreAuthorize("hasRole('ADMIN')")
    public ActivityResponse updateActivityStatus(@PathVariable UUID id,
                                                 @Valid @RequestBody ActivityStatusRequest request) {
        return activityService.updateStatus(id, request.status());
    }

    @DeleteMapping("/activities/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void deactivateActivity(@PathVariable UUID id) {
        activityService.deactivate(id);
    }

    // ── Visitor Types ─────────────────────────────────────────────────────────

    @GetMapping("/visitor-types")
    public List<VisitorTypeResponse> getVisitorTypes() {
        return visitorTypeService.getAll();
    }

    @GetMapping("/visitor-types/{id}")
    public VisitorTypeResponse getVisitorTypeById(@PathVariable UUID id) {
        return visitorTypeService.getById(id);
    }

    @PostMapping("/visitor-types")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public VisitorTypeResponse createVisitorType(@Valid @RequestBody VisitorTypeRequest request) {
        return visitorTypeService.createVisitorType(request);
    }

    @DeleteMapping("/visitor-types/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void deactivateVisitorType(@PathVariable UUID id) {
        visitorTypeService.deactivate(id);
    }

    // ── Tariffs ───────────────────────────────────────────────────────────────

    @GetMapping("/tariffs")
    public List<TariffResponse> getTariffs() {
        return tariffService.getAll();
    }

    @GetMapping("/tariffs/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public List<TariffResponse> getTariffsForAdministration() {
        return tariffService.getAllForAdministration();
    }

    @GetMapping("/tariffs/{id}")
    public TariffResponse getTariffById(@PathVariable UUID id) {
        return tariffService.getById(id);
    }

    @GetMapping("/activities/{activityId}/tariffs")
    public List<TariffResponse> getTariffsByActivity(@PathVariable UUID activityId) {
        return tariffService.getByActivity(activityId);
    }

    @PostMapping("/tariffs")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('ADMIN')")
    public TariffResponse createTariff(@Valid @RequestBody TariffRequest request) {
        return tariffService.createTariff(request);
    }

    @PutMapping("/tariffs/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public TariffResponse updateTariff(@PathVariable UUID id,
                                       @Valid @RequestBody TariffRequest request) {
        return tariffService.updateTariff(id, request);
    }

    @PutMapping("/tariffs/admin/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public TariffResponse editTariff(@PathVariable UUID id, @Valid @RequestBody TariffRequest request) {
        return tariffService.updateTariffPreservingStatus(id, request);
    }

    @PutMapping("/tariffs/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public TariffResponse activateTariff(@PathVariable UUID id) {
        return tariffService.activate(id);
    }

    @DeleteMapping("/tariffs/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('ADMIN')")
    public void deactivateTariff(@PathVariable UUID id) {
        tariffService.deactivate(id);
    }
}
