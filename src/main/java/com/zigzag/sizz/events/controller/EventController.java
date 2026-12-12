package com.zigzag.sizz.events.controller;

import java.util.List;
import java.util.UUID;

import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.zigzag.sizz.events.dto.EventRequest;
import com.zigzag.sizz.events.dto.EventResponse;
import com.zigzag.sizz.events.service.EventImageService;
import com.zigzag.sizz.events.service.EventService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/events")
public class EventController {

    private final EventService eventService;
    private final EventImageService imageService;

    public EventController(EventService eventService, EventImageService imageService) {
        this.eventService = eventService;
        this.imageService = imageService;
    }

    @GetMapping
    public List<EventResponse> listPublished() {
        return eventService.listPublished();
    }

    @Operation(summary = "Ver un evento publicado")
    @GetMapping("/{id}")
    public EventResponse getPublished(@PathVariable UUID id) {
        return eventService.getPublished(id);
    }

    @Operation(summary = "Crear un evento en borrador", description = "Solo ADMIN y CONTROL. El evento queda en DRAFT y no aparece en la lista pública hasta publicarse.")
    @SecurityRequirement(name = "bearerAuth")

    // Solo ADMIN y CONTROL pueden crear eventos.
    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
    public ResponseEntity<EventResponse> create(@Valid @RequestBody EventRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID createdBy = UUID.fromString(jwt.getClaimAsString("uid"));
        return ResponseEntity.status(HttpStatus.CREATED).body(eventService.create(request, createdBy));
    }

    @Operation(summary = "Listar todos los eventos, incluidos los borradores")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/manage")
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
    public List<EventResponse> listAll() {
        return eventService.listAll();
    }

    @Operation(summary = "Publicar un evento en borrador")
    @SecurityRequirement(name = "bearerAuth")
    @PatchMapping("/{id}/publish")
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
    public EventResponse publish(@PathVariable UUID id) {
        return eventService.publish(id);
    }

    @Operation(summary = "Editar un evento en borrador o publicado")
    @SecurityRequirement(name = "bearerAuth")
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
    public EventResponse update(@PathVariable UUID id, @Valid @RequestBody EventRequest request) {
        return eventService.update(id, request);
    }

    @Operation(summary = "Eliminar un evento en borrador")
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        eventService.deleteDraft(id);
        return ResponseEntity.noContent().build();
    }
    @Operation(summary = "Ver una imagen de un evento publicado", description = "Pública para usarse en <img>; se guarda en caché un año.")
    @GetMapping("/{id}/images/{imageId}")
    public ResponseEntity<Resource> image(@PathVariable UUID id, @PathVariable UUID imageId) {
        return imageService.servePublic(id, imageId);
    }

    @Operation(summary = "Vista previa de una imagen en la consola", description = "Incluye borradores; sin caché.")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/{id}/images/{imageId}/preview")
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
    public ResponseEntity<Resource> imagePreview(@PathVariable UUID id, @PathVariable UUID imageId) {
        return imageService.servePreview(id, imageId);
    }

    @Operation(summary = "Subir una imagen al evento", description = "JPG, PNG o WebP de hasta 5 MB; máximo 8 por evento.")
    @SecurityRequirement(name = "bearerAuth")
    @PostMapping(path = "/{id}/images", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
        public EventResponse uploadImage(@PathVariable UUID id, @RequestParam("file") MultipartFile file,
            @AuthenticationPrincipal Jwt jwt) {
        return imageService.upload(id, file, UUID.fromString(jwt.getClaimAsString("uid")));
    }

    @Operation(summary = "Usar una imagen como portada")
    @SecurityRequirement(name = "bearerAuth")
    @PatchMapping("/{id}/images/{imageId}/cover")
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
    public EventResponse makeCover(@PathVariable UUID id, @PathVariable UUID imageId) {
        return imageService.makeCover(id, imageId);
    }

    @Operation(summary = "Quitar una imagen del evento")
    @SecurityRequirement(name = "bearerAuth")
    @DeleteMapping("/{id}/images/{imageId}")
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
    public EventResponse deleteImage(@PathVariable UUID id, @PathVariable UUID imageId) {
        return imageService.delete(id, imageId);
    }
}
