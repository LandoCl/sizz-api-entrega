package com.zigzag.sizz.events.controller;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.core.io.Resource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.multipart.MultipartHttpServletRequest;
import org.springframework.web.server.ResponseStatusException;

import com.zigzag.sizz.events.dto.ParticipantResponse;
import com.zigzag.sizz.events.dto.RegistrationRequest;
import com.zigzag.sizz.events.dto.RegistrationResponse;
import com.zigzag.sizz.events.service.RegistrationService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/events/{eventId}/registrations")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    // Pública: se inscribe con nombre y correo, sin cuenta (SecurityConfig permite este POST)
    @Operation(summary = "Inscribirse a un evento publicado")
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<RegistrationResponse> register(@PathVariable UUID eventId,
            @Valid @RequestBody RegistrationRequest request) {
        return withRetry(() -> registrationService.register(eventId, request, Map.of()));
    }

    // Con documentos: "data" lleva el mismo JSON y cada archivo va con el id de su pregunta como nombre
    @Operation(summary = "Inscribirse a un evento publicado con documentos")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<RegistrationResponse> registerWithFiles(@PathVariable UUID eventId,
            @Valid @RequestPart("data") RegistrationRequest request, MultipartHttpServletRequest multipart) {
        Map<UUID, MultipartFile> files = new HashMap<>();
        multipart.getFileMap().forEach((name, file) -> {
            if (!name.equals("data")) {
                files.put(fieldId(name), file);
            }
        });
        return withRetry(() -> registrationService.register(eventId, request, files));
    }

    @Operation(summary = "Lista de inscritos de un evento")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
    public List<ParticipantResponse> list(@PathVariable UUID eventId) {
        return registrationService.list(eventId);
    }

    @Operation(summary = "Documento que subió un inscrito")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/{participantId}/files/{fieldId}")
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
    public ResponseEntity<Resource> document(@PathVariable UUID eventId, @PathVariable UUID participantId,
            @PathVariable UUID fieldId) {
        return registrationService.document(eventId, participantId, fieldId);
    }

    // Si dos inscripciones de distintos eventos piden el mismo folio a la vez, la base rechaza una: se reintenta
    private ResponseEntity<RegistrationResponse> withRetry(Supplier<RegistrationResponse> register) {
        for (int attempt = 1;; attempt++) {
            try {
                return ResponseEntity.status(HttpStatus.CREATED).body(register.get());
            } catch (DataIntegrityViolationException exception) {
                if (attempt == 3) {
                    throw exception;
                }
            }
        }
    }

    private UUID fieldId(String name) {
        try {
            return UUID.fromString(name);
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Archivo con un nombre no válido.");
        }
    }
}
