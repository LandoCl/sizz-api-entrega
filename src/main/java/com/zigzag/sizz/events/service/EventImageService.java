package com.zigzag.sizz.events.service;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.zigzag.sizz.events.dto.EventResponse;
import com.zigzag.sizz.events.model.Event;
import com.zigzag.sizz.events.model.EventImage;
import com.zigzag.sizz.events.model.EventStatus;
import com.zigzag.sizz.events.repository.EventImageRepository;

@Service
public class EventImageService {

    static final int MAX_IMAGES = 8;
    static final long MAX_BYTES = 5L * 1024 * 1024;

    private final EventService eventService;
    private final EventImageRepository imageRepository;
    private final EventImageStorage storage;

    public EventImageService(EventService eventService, EventImageRepository imageRepository,
            EventImageStorage storage) {
        this.eventService = eventService;
        this.imageRepository = imageRepository;
        this.storage = storage;
    }

    @Transactional
    public EventResponse upload(UUID eventId, MultipartFile file, UUID uploadedBy) {
        // Bloquea el evento: dos subidas al mismo tiempo no pasan el límite de imágenes
        var event = lockEditable(eventId);
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecciona una imagen.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La imagen supera los 5 MB.");
        }

        var images = imageRepository.findByEventIdOrderByPositionAsc(eventId);
        if (images.size() >= MAX_IMAGES) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El evento ya tiene " + MAX_IMAGES + " imágenes.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pudo leer la imagen.");
        }
        // Se revisa el contenido, no la extensión: un .jpg renombrado no pasa
        var type = detect(bytes);
        if (type == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Solo se aceptan imágenes JPG, PNG o WebP.");
        }

        int position = images.isEmpty() ? 0 : images.get(images.size() - 1).getPosition() + 1;
        String key = storage.save(bytes, type.mediaType(), type.extension(), uploadedBy);
        imageRepository.save(new EventImage(eventId, key, type.mediaType(), bytes.length, position));
        return eventService.toResponse(event);
    }

    @Transactional
    public EventResponse delete(UUID eventId, UUID imageId) {
        var event = lockEditable(eventId);
        var image = findImage(eventId, imageId);
        imageRepository.delete(image);
        storage.deleteAfterCommit(List.of(image.getStorageKey()));
        return eventService.toResponse(event);
    }

    // La portada es la de menor posición: basta con ponerla antes de la primera
    @Transactional
    public EventResponse makeCover(UUID eventId, UUID imageId) {
        var event = lockEditable(eventId);
        var image = findImage(eventId, imageId);
        var first = imageRepository.findByEventIdOrderByPositionAsc(eventId).get(0);
        if (!first.getId().equals(image.getId())) {
            image.moveTo(first.getPosition() - 1);
        }
        return eventService.toResponse(event);
    }

    // Pública, para <img> del portal: solo de eventos publicados. El id no cambia, así que se guarda en caché un año
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> servePublic(UUID eventId, UUID imageId) {
        if (!eventService.isPublished(eventId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La imagen no existe.");
        }
        return serve(eventId, imageId, CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable());
    }

    // Vista previa para la consola (ADMIN/CONTROL), también de borradores; sin caché compartida
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> servePreview(UUID eventId, UUID imageId) {
        return serve(eventId, imageId, CacheControl.noStore());
    }

    private ResponseEntity<Resource> serve(UUID eventId, UUID imageId, CacheControl cache) {
        var image = findImage(eventId, imageId);
        var file = storage.load(image.getStorageKey());
        if (file == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La imagen no existe.");
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getMediaType()))
                .contentLength(image.getSizeBytes())
                .cacheControl(cache)
                .body(file);
    }

    // Igual que al editar el evento: cerrado o cancelado ya no se toca
    private Event lockEditable(UUID eventId) {
        var event = eventService.findForUpdateOrThrow(eventId);
        if (event.getStatus() == EventStatus.CLOSED || event.getStatus() == EventStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Un evento cerrado o cancelado ya no se puede editar.");
        }
        return event;
    }

    private EventImage findImage(UUID eventId, UUID imageId) {
        return imageRepository.findByIdAndEventId(imageId, eventId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "La imagen no existe."));
    }

    // Mismo método que becas: los primeros bytes dicen qué tipo de archivo es
    private ImageType detect(byte[] bytes) {
        if (bytes.length >= 8 && (bytes[0] & 255) == 137 && bytes[1] == 'P' && bytes[2] == 'N' && bytes[3] == 'G') {
            return new ImageType("image/png", ".png");
        }
        if (bytes.length >= 3 && (bytes[0] & 255) == 255 && (bytes[1] & 255) == 216 && (bytes[2] & 255) == 255) {
            return new ImageType("image/jpeg", ".jpg");
        }
        if (bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F'
                && bytes[8] == 'W' && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P') {
            return new ImageType("image/webp", ".webp");
        }
        return null;
    }

    private record ImageType(String mediaType, String extension) {

    }
}