package com.zigzag.sizz.events.service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.zigzag.sizz.events.dto.EventRequest;
import com.zigzag.sizz.events.dto.EventResponse;
import com.zigzag.sizz.events.model.Event;
import com.zigzag.sizz.events.model.EventImage;
import com.zigzag.sizz.events.model.EventStatus;
import com.zigzag.sizz.events.repository.EventImageRepository;
import com.zigzag.sizz.events.repository.EventRepository;

@Service
public class EventService {

    private final EventRepository eventRepository;
    private final EventImageRepository imageRepository;
    private final EventImageStorage imageStorage;

    public EventService(EventRepository eventRepository, EventImageRepository imageRepository,
            EventImageStorage imageStorage) {
        this.eventRepository = eventRepository;
        this.imageRepository = imageRepository;
        this.imageStorage = imageStorage;
    }

    @Transactional(readOnly = true)
    public List<EventResponse> listPublished() {
        return toResponses(eventRepository.findUpcomingByStatus(EventStatus.PUBLISHED, Instant.now()));
    }

    @Transactional(readOnly = true)
    public List<EventResponse> listAll() {
        return toResponses(eventRepository.findAll(Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    // Un evento con sus imágenes (una consulta)
    public EventResponse toResponse(Event event) {
        var imageIds = imageRepository.findByEventIdOrderByPositionAsc(event.getId())
                .stream().map(EventImage::getId).toList();
        return EventResponse.fromEntity(event, imageIds);
    }

    // Varios eventos con sus imágenes en una sola consulta, no una por evento
    private List<EventResponse> toResponses(List<Event> events) {
        if (events.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<UUID>> imagesByEvent = imageRepository
                .findByEventIdInOrderByPositionAsc(events.stream().map(Event::getId).toList())
                .stream()
                .collect(Collectors.groupingBy(EventImage::getEventId,
                        Collectors.mapping(EventImage::getId, Collectors.toList())));
        return events.stream()
                .map(event -> EventResponse.fromEntity(event, imagesByEvent.getOrDefault(event.getId(), List.of())))
                .toList();
    }

    // Crea un evento en borrador
    @Transactional
    public EventResponse create(EventRequest request, UUID createdBy) {
        validateDates(request);
        var event = new Event(
                request.title().trim(),
                blankToNull(request.description()),
                blankToNull(request.category()),
                blankToNull(request.audience()),
                blankToNull(request.venue()),
                request.startDate(),
                request.endDate(),
                request.capacity(),
                request.costCents(),
                createdBy);
        return EventResponse.fromEntity(eventRepository.save(event), List.of());
    }

    @Transactional
    public EventResponse update(UUID id, EventRequest request) {
        var event = findForUpdateOrThrow(id);
        if (event.getStatus() == EventStatus.CLOSED || event.getStatus() == EventStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Un evento cerrado o cancelado ya no se puede editar.");
        }
        validateDates(request);
        var category = blankToNull(request.category());
        if (event.getStatus() == EventStatus.PUBLISHED) {
            requireCompleteForPublication(category, request.startDate());
        }
        event.update(
                request.title().trim(),
                blankToNull(request.description()),
                category,
                blankToNull(request.audience()),
                blankToNull(request.venue()),
                request.startDate(),
                request.endDate(),
                request.capacity(),
                request.costCents());
        return toResponse(event);
    }

    @Transactional
    public EventResponse publish(UUID id) {
        var event = findForUpdateOrThrow(id);
        if (event.getStatus() != EventStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Solo se puede publicar un evento en borrador.");
        }
        requireCompleteForPublication(event.getCategory(), event.getStartDate());
        event.publish();
        return toResponse(event);
    }

    @Transactional
    public void deleteDraft(UUID id) {
        var event = findForUpdateOrThrow(id);
        if (event.getStatus() != EventStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Solo se pueden eliminar eventos en borrador.");
        }
                imageStorage.deleteAfterCommit(imageRepository.findByEventIdOrderByPositionAsc(id)
                .stream().map(EventImage::getStorageKey).toList());
        eventRepository.delete(event);
    }

    private Event findOrThrow(UUID id) {
        return eventRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El evento no existe."));
    }

    Event findForUpdateOrThrow(UUID id) {
        return eventRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El evento no existe."));
    }

    private void validateDates(EventRequest request) {
        if (request.endDate() != null && request.startDate() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica la fecha de inicio del evento.");
        }
        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "La fecha de fin no puede ser anterior a la de inicio.");
        }
    }

    private void requireCompleteForPublication(String category, Instant startDate) {
        if (category == null || startDate == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Para publicar, el evento necesita al menos categoría y fecha de inicio.");
        }
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
    
    @Transactional(readOnly = true)
    public boolean isPublished(UUID id) {
        return eventRepository.findById(id).map(e -> e.getStatus() == EventStatus.PUBLISHED).orElse(false);
    }
    @Transactional(readOnly = true)
    public EventResponse getPublished(UUID id) {
        var event = findOrThrow(id);
        if (event.getStatus() != EventStatus.PUBLISHED) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El evento no existe.");
        }
        return toResponse(event);
    }
}
