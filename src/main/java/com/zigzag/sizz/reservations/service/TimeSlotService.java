package com.zigzag.sizz.reservations.service;

import com.zigzag.sizz.admin.service.MuseumCapacity;
import com.zigzag.sizz.reservations.dto.AvailabilityResponse;
import com.zigzag.sizz.reservations.model.ScheduleTemplate;
import com.zigzag.sizz.reservations.model.TimeSlot;
import com.zigzag.sizz.reservations.model.TimeSlotAudit;
import com.zigzag.sizz.reservations.dto.TimeSlotAuditResponse;
import com.zigzag.sizz.reservations.dto.TimeSlotClosureRequest;
import com.zigzag.sizz.reservations.dto.TimeSlotExceptionRequest;
import com.zigzag.sizz.reservations.dto.TimeSlotUpdateRequest;
import com.zigzag.sizz.reservations.repository.TimeSlotAuditRepository;
import com.zigzag.sizz.reservations.repository.ScheduleTemplateRepository;
import com.zigzag.sizz.reservations.repository.TimeSlotRepository;
import com.zigzag.sizz.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class TimeSlotService {

    private final TimeSlotRepository timeSlotRepository;
    private final ScheduleTemplateRepository templateRepository;
    private final TimeSlotAuditRepository auditRepository;
    private final UserRepository userRepository;

    private final MuseumCapacity museumCapacity;

    public TimeSlotService(MuseumCapacity museumCapacity, TimeSlotRepository timeSlotRepository,
                           ScheduleTemplateRepository templateRepository,
                           TimeSlotAuditRepository auditRepository,
                           UserRepository userRepository) {
        this.timeSlotRepository = timeSlotRepository;
        this.museumCapacity = museumCapacity;
        this.templateRepository = templateRepository;
        this.auditRepository = auditRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<AvailabilityResponse> getAvailability(LocalDate date) {
        LocalDate today = LocalDate.now();
        LocalTime currentTime = LocalTime.now();
        if (date.isBefore(today)) return List.of();
        return timeSlotRepository.findByActivityIdAndSlotDateAndStatus(null, date, "AVAILABLE")
                .stream()
                .filter(slot -> slot.hasCapacity(1))
                .filter(slot -> !date.isEqual(today) || slot.getStartTime().isAfter(currentTime))
                .map(AvailabilityResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AvailabilityResponse> getSlotsByActivityAndDate(UUID activityId, LocalDate date) {
        return timeSlotRepository.findByActivityIdAndSlotDate(null, date)
                .stream()
                .map(AvailabilityResponse::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<AvailabilityResponse> getSlotsBetween(UUID activityId, LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);
        return timeSlotRepository.findBySlotDateBetweenOrderBySlotDateAscStartTimeAsc(fromDate, toDate)
                .stream()
                .map(AvailabilityResponse::fromEntity)
                .toList();
    }

    @Transactional
    public List<AvailabilityResponse> generateSlots(UUID templateId, LocalDate fromDate, LocalDate toDate) {
        validateDateRange(fromDate, toDate);

        int capacity = museumCapacity.lockCurrent();
        ScheduleTemplate template = templateRepository.findByIdForUpdate(templateId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Plantilla de horario no encontrada"));

        // Tarea 5 (revisión): Rechazar generación desde plantilla desactivada
        if (!Boolean.TRUE.equals(template.getActive())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se pueden generar franjas desde una plantilla desactivada");
        }

        List<TimeSlot> createdSlots = new ArrayList<>();

        LocalDate current = fromDate;
        while (!current.isAfter(toDate)) {
            if (current.getDayOfWeek().getValue() == template.getDayOfWeek()) {
                boolean exists = timeSlotRepository.existsByActivityIdAndSlotDateAndStartTime(
                        null, current, template.getStartTime());

                if (!exists) {
                    boolean overlaps = timeSlotRepository.findByActivityIdAndSlotDate(null, current)
                            .stream().anyMatch(existing -> existing.getStartTime().isBefore(template.getEndTime())
                                    && existing.getEndTime().isAfter(template.getStartTime()));
                    if (overlaps) {
                        throw new ResponseStatusException(HttpStatus.CONFLICT,
                                "La plantilla se traslapa con una franja existente el " + current);
                    }
                    TimeSlot slot = new TimeSlot(
                            null,
                            template.getStartTime(),
                            template.getEndTime(),
                            capacity,
                            0,
                            "AVAILABLE",
                            Instant.now(),
                            current
                    );
                    createdSlots.add(timeSlotRepository.save(slot));
                }
            }
            current = current.plusDays(1);
        }

        return createdSlots.stream()
                .map(AvailabilityResponse::fromEntity)
                .toList();
    }

    @Transactional
    public AvailabilityResponse createException(TimeSlotExceptionRequest request, UUID actorId) {
        validateFutureSlot(request.slotDate(), request.startTime());
        if (!request.endTime().isAfter(request.startTime())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La hora de fin debe ser posterior al inicio");
        }
        int capacity = museumCapacity.lockCurrent();
        if (request.maxCapacity() > capacity) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "El cupo no puede superar el aforo máximo del museo.");
        List<TimeSlot> sameDateSlots = timeSlotRepository.findByActivityIdAndSlotDate(
                null, request.slotDate());
        boolean overlaps = sameDateSlots.stream().anyMatch(slot ->
                slot.getStartTime().isBefore(request.endTime()) && slot.getEndTime().isAfter(request.startTime()));
        if (overlaps) throw new ResponseStatusException(HttpStatus.CONFLICT, "La franja se traslapa con otra franja");

        TimeSlot slot = new TimeSlot(null, request.startTime(), request.endTime(),
                request.maxCapacity(), 0, "AVAILABLE", Instant.now(), request.slotDate());
        slot.setCapacityOverride(request.maxCapacity());
        slot = timeSlotRepository.save(slot);
        String changes = "{\"slotDate\":\"" + request.slotDate()
                + "\",\"startTime\":\"" + request.startTime() + "\",\"endTime\":\"" + request.endTime()
                + "\",\"maxCapacity\":" + request.maxCapacity() + "}";
        auditRepository.save(new TimeSlotAudit(slot, "EXCEPTION_CREATED", changes, auditUserId(actorId), "Disponibilidad extraordinaria"));
        return AvailabilityResponse.fromEntity(slot);
    }

    @Transactional
    public List<AvailabilityResponse> closeRange(TimeSlotClosureRequest request, UUID actorId) {
        validateDateRange(request.fromDate(), request.toDate());
        museumCapacity.lockCurrent();
        List<TimeSlot> slots = timeSlotRepository.findByActivityAndSlotDateBetweenForUpdate(
                null, request.fromDate(), request.toDate());
        if (slots.stream().anyMatch(slot -> slot.getReservedCount() > 0)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede cerrar el rango porque contiene reservaciones activas; reubíquelas primero");
        }
        List<AvailabilityResponse> changed = new ArrayList<>();
        for (TimeSlot slot : slots) {
            if ("CLOSED".equals(slot.getStatus())) continue;
            String previous = slot.getStatus();
            slot.setStatus("CLOSED");
            TimeSlot saved = timeSlotRepository.save(slot);
            auditRepository.save(new TimeSlotAudit(saved, "RANGE_CLOSED",
                    "{\"status\":{\"from\":\"" + previous + "\",\"to\":\"CLOSED\"}}",
                    auditUserId(actorId), request.reason().trim()));
            changed.add(AvailabilityResponse.fromEntity(saved));
        }
        return changed;
    }

    @Transactional
    public AvailabilityResponse updateSlot(UUID slotId, TimeSlotUpdateRequest request, UUID actorId) {
        museumCapacity.lockCurrent();
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Franja horaria no encontrada"));
        if (request.maxCapacity() != null && request.maxCapacity() != slot.getMaxCapacity()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El cupo solo se define al crear un horario extraordinario.");
        }
        if (request.startTime() == null && request.endTime() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica al menos una hora para cambiar");
        }
        LocalTime start = request.startTime() == null ? slot.getStartTime() : request.startTime();
        LocalTime end = request.endTime() == null ? slot.getEndTime() : request.endTime();
        if (!end.isAfter(start)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La hora de fin debe ser posterior al inicio");
        boolean timeChanged = !start.equals(slot.getStartTime()) || !end.equals(slot.getEndTime());
        if (timeChanged && slot.getReservedCount() > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede cambiar el horario de una franja con reservaciones activas");
        }
        if (timeChanged) {
            boolean overlaps = timeSlotRepository.findByActivityIdAndSlotDate(null, slot.getSlotDate())
                    .stream().filter(other -> !other.getId().equals(slotId))
                    .anyMatch(other -> other.getStartTime().isBefore(end) && other.getEndTime().isAfter(start));
            if (overlaps) throw new ResponseStatusException(HttpStatus.CONFLICT, "El horario se traslapa con otra franja");
        }
        if (request.reason() != null && request.reason().length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El motivo no puede superar 500 caracteres");
        }

        if (!timeChanged) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Los valores enviados no producen cambios");
        String changes = "{\"startTime\":{\"from\":\"" + slot.getStartTime() + "\",\"to\":\"" + start
                + "\"},\"endTime\":{\"from\":\"" + slot.getEndTime() + "\",\"to\":\"" + end + "\"}}";
        slot.setStartTime(start);
        slot.setEndTime(end);
        TimeSlot saved = timeSlotRepository.save(slot);
        auditRepository.save(new TimeSlotAudit(saved, "SLOT_UPDATED", changes, auditUserId(actorId),
                request.reason() == null ? null : request.reason().trim()));
        return AvailabilityResponse.fromEntity(saved);
    }

    @Transactional
    public AvailabilityResponse updateSlotStatus(UUID slotId, String status) {
        return updateSlotStatus(slotId, status, null, null);
    }

    @Transactional
    public AvailabilityResponse updateSlotStatus(UUID slotId, String status, UUID actorId, String reason) {
        // Tarea 9: Usar bloqueo pesimista para no sobrescribir cambios concurrentes de cupo
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(slotId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Franja horaria no encontrada"));

        String normalizedStatus = status.trim().toUpperCase();
        if (reason != null && reason.length() > 500) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El motivo no puede superar 500 caracteres");
        }
        if (!List.of("AVAILABLE", "CLOSED", "FULL").contains(normalizedStatus)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Estado inválido. Debe ser AVAILABLE, CLOSED o FULL");
        }

        if ("AVAILABLE".equals(normalizedStatus) && slot.getReservedCount() >= slot.getMaxCapacity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "No se puede habilitar una franja sin cupo disponible");
        }
        if ("FULL".equals(normalizedStatus) && slot.getReservedCount() < slot.getMaxCapacity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "FULL sólo aplica cuando la franja alcanzó su capacidad");
        }
        if ("CLOSED".equals(normalizedStatus) && slot.getReservedCount() > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede cerrar una franja con reservaciones activas; reubíquelas primero");
        }

        String oldStatus = slot.getStatus();
        if (normalizedStatus.equals(oldStatus)) return AvailabilityResponse.fromEntity(slot);
        slot.setStatus(normalizedStatus);
        TimeSlot updated = timeSlotRepository.save(slot);
        auditRepository.save(new TimeSlotAudit(updated, "STATUS_CHANGE",
                "{\"status\":{\"from\":\"" + oldStatus + "\",\"to\":\"" + normalizedStatus + "\"}}",
                actorId != null && userRepository.existsById(actorId) ? actorId : null,
                reason == null ? null : reason.trim()));
        return AvailabilityResponse.fromEntity(updated);
    }

    @Transactional(readOnly = true)
    public List<TimeSlotAuditResponse> getHistory(UUID slotId) {
        if (!timeSlotRepository.existsById(slotId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Franja horaria no encontrada");
        }
        return auditRepository.findByTimeSlotIdOrderByCreatedAtDesc(slotId).stream()
                .map(TimeSlotAuditResponse::fromEntity).toList();
    }

    private void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (toDate.isBefore(fromDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La fecha de fin debe ser igual o posterior a la fecha de inicio");
        }
        if (java.time.temporal.ChronoUnit.DAYS.between(fromDate, toDate) > 365) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El rango máximo permitido es de 366 días");
        }
    }

    private void validateFutureSlot(LocalDate date, LocalTime startTime) {
        LocalDate today = LocalDate.now();
        LocalTime currentTime = LocalTime.now();
        if (date.isBefore(today) || date.isEqual(today) && !startTime.isAfter(currentTime)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La franja extraordinaria debe ser futura");
        }
    }

    private UUID auditUserId(UUID userId) {
        return userId != null && userRepository.existsById(userId) ? userId : null;
    }
}
