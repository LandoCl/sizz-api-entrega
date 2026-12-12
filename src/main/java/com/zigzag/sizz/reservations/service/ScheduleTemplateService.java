package com.zigzag.sizz.reservations.service;

import com.zigzag.sizz.admin.service.MuseumCapacity;
import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.catalog.repository.ActivityRepository;
import com.zigzag.sizz.reservations.dto.ScheduleTemplateRequest;
import com.zigzag.sizz.reservations.dto.ScheduleTemplateResponse;
import com.zigzag.sizz.reservations.model.ScheduleTemplate;
import com.zigzag.sizz.reservations.repository.ScheduleTemplateRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Service
public class ScheduleTemplateService {

    private final ScheduleTemplateRepository templateRepository;
    private final ActivityRepository activityRepository;

    private final MuseumCapacity museumCapacity;

    public ScheduleTemplateService(MuseumCapacity museumCapacity, ScheduleTemplateRepository templateRepository,
                                   ActivityRepository activityRepository) {
        this.museumCapacity = museumCapacity;
        this.templateRepository = templateRepository;
        this.activityRepository = activityRepository;
    }

    @Transactional(readOnly = true)
    public List<ScheduleTemplateResponse> getAllTemplates() {
        return templateRepository.findByActiveTrue()
                .stream()
                .map(ScheduleTemplateResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public ScheduleTemplateResponse getTemplateById(UUID id) {
        ScheduleTemplate template = templateRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plantilla de horario no encontrada"));
        return ScheduleTemplateResponse.fromEntity(template);
    }

    @Transactional(readOnly = true)
    public List<ScheduleTemplateResponse> getByActivity(UUID activityId) {
        Activity activity = activityRepository.findById(activityId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Actividad no encontrada"));
        return templateRepository.findByActivityAndActiveTrue(null)
                .stream()
                .map(ScheduleTemplateResponse::fromEntity)
                .toList();
    }

    @Transactional
    public ScheduleTemplateResponse createTemplate(ScheduleTemplateRequest request) {
        if (!request.endTime().isAfter(request.startTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La hora de fin debe ser posterior a la hora de inicio");
        }

        int capacity = museumCapacity.lockCurrent();

        if (Boolean.TRUE.equals(request.active()) || request.active() == null) {
            rejectOverlap(request, null, null);
        }

        ScheduleTemplate template = new ScheduleTemplate(
                null,
                request.dayOfWeek(),
                request.startTime(),
                request.endTime(),
                capacity,
                request.active() != null ? request.active() : true
        );

        ScheduleTemplate saved = templateRepository.save(template);
        return ScheduleTemplateResponse.fromEntity(saved);
    }

    @Transactional
    public ScheduleTemplateResponse updateTemplate(UUID id, ScheduleTemplateRequest request) {
        if (!request.endTime().isAfter(request.startTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La hora de fin debe ser posterior a la hora de inicio");
        }

        int capacity = museumCapacity.lockCurrent();
        ScheduleTemplate template = templateRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plantilla de horario no encontrada"));


        boolean willBeActive = request.active() == null ? Boolean.TRUE.equals(template.getActive()) : request.active();
        if (willBeActive) rejectOverlap(request, null, id);

        template.setActivity(null);
        template.setDayOfWeek(request.dayOfWeek());
        template.setStartTime(request.startTime());
        template.setEndTime(request.endTime());
        template.setMaxCapacity(capacity);
        if (request.active() != null) {
            template.setActive(request.active());
        }

        ScheduleTemplate updated = templateRepository.save(template);
        return ScheduleTemplateResponse.fromEntity(updated);
    }

    @Transactional
    public void deactivateTemplate(UUID id) {
        ScheduleTemplate template = templateRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plantilla de horario no encontrada"));
        template.setActive(false);
        templateRepository.save(template);
    }

    private void rejectOverlap(ScheduleTemplateRequest request, UUID activityId, UUID excludedId) {
        boolean overlaps = excludedId == null
                ? templateRepository.existsByActivityIdAndDayOfWeekAndActiveTrueAndStartTimeLessThanAndEndTimeGreaterThan(
                    activityId, request.dayOfWeek(), request.endTime(), request.startTime())
                : templateRepository.existsByActivityIdAndDayOfWeekAndActiveTrueAndStartTimeLessThanAndEndTimeGreaterThanAndIdNot(
                    activityId, request.dayOfWeek(), request.endTime(), request.startTime(), excludedId);
        if (overlaps) throw new ResponseStatusException(HttpStatus.CONFLICT, "La plantilla se traslapa con otra activa del mismo día");
    }
}
