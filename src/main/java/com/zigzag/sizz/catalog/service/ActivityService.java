package com.zigzag.sizz.catalog.service;

import com.zigzag.sizz.catalog.dto.ActivityRequest;
import com.zigzag.sizz.catalog.dto.ActivityResponse;
import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.catalog.repository.ActivityRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.UUID;

@Service
public class ActivityService {

    private final ActivityRepository activityRepository;

    public ActivityService(ActivityRepository activityRepository) {
        this.activityRepository = activityRepository;
    }

    @Transactional(readOnly = true)
    public List<ActivityResponse> getAllActivities() {
        return activityRepository.findByActiveTrueOrderByCatalogOrderAscIdAsc()
                .stream()
                .map(ActivityResponse::fromEntity)
                .toList();
    }

    @Transactional
    public void reorderActivities(List<UUID> ids) {
        var uniqueIds = new HashSet<>(ids);
        if (uniqueIds.size() != ids.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El orden contiene experiencias duplicadas.");
        }
        var active = activityRepository.findActiveForUpdate().stream()
                .collect(Collectors.toMap(Activity::getId, Function.identity()));
        if (!active.keySet().equals(uniqueIds)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El catálogo cambió. Actualiza la lista de experiencias e intenta de nuevo.");
        }
        for (int index = 0; index < ids.size(); index++) {
            active.get(ids.get(index)).setCatalogOrder(index + 1);
        }
    }

    @Transactional(readOnly = true)
    public ActivityResponse getActivityById(UUID id) {
        return activityRepository.findById(id)
                .map(ActivityResponse::fromEntity)
                .orElseThrow(() -> new IllegalArgumentException("Activity not found"));
    }

    @Transactional
    public ActivityResponse createActivity(ActivityRequest request) {
        Instant now = Instant.now();
        Activity activity = new Activity(
                request.name(),
                request.description(),
                request.duration(),
                true,
                now,
                now,
                request.topic(),
                request.minAge(),
                request.maxAge(),
                request.maxCapacity(),
                request.location(),
                request.targetAudience(),
                request.status() != null && !request.status().isBlank() ? request.status() : "DRAFT",
                request.catalogOrder() != null ? request.catalogOrder() : 0,
                request.color(),
                request.tag(),
                request.showInCatalog() != null ? request.showInCatalog() : true,
                request.isReservable() != null ? request.isReservable() : true
        );
        return ActivityResponse.fromEntity(activityRepository.save(activity));
    }

    @Transactional
    public ActivityResponse updateActivity(UUID id, ActivityRequest request) {
        Activity activity = activityRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Activity not found"));
        activity.updateActivity(
                request.name(),
                request.description(),
                request.duration(),
                activity.isActive(),
                request.topic(),
                request.minAge(),
                request.maxAge(),
                request.maxCapacity(),
                request.location(),
                request.targetAudience(),
                request.status(),
                request.catalogOrder(),
                request.color(),
                request.tag(),
                request.showInCatalog(),
                request.isReservable()
        );
        return ActivityResponse.fromEntity(activity);
    }

    @Transactional
    public ActivityResponse updateStatus(UUID id, String status) {
        Activity activity = activityRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Activity not found"));
        activity.setStatus(status);
        activity.setUpdatedAt(Instant.now());
        return ActivityResponse.fromEntity(activity);
    }

    @Transactional
    public void deactivate(UUID id) {
        Activity activity = activityRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Activity not found"));
        activity.setActive(false);
        activity.setUpdatedAt(Instant.now());
    }
}
