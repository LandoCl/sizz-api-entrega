package com.zigzag.sizz.events.controller;

import java.util.UUID;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.zigzag.sizz.events.dto.EventFormRequest;
import com.zigzag.sizz.events.dto.EventFormResponse;
import com.zigzag.sizz.events.service.EventFormService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/events/{eventId}/form")
public class EventFormController {

    private final EventFormService eventFormService;

    public EventFormController(EventFormService eventFormService) {
        this.eventFormService = eventFormService;
    }

    // el portal la pide para pintar la inscripción
    @Operation(summary = "Formulario de inscripción de un evento publicado")
    @GetMapping
    public EventFormResponse get(@PathVariable UUID eventId) {
        return eventFormService.getPublic(eventId);
    }

    @Operation(summary = "Formulario de inscripción en la consola (incluye borradores)")
    @SecurityRequirement(name = "bearerAuth")
    @GetMapping("/manage")
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
    public EventFormResponse getManage(@PathVariable UUID eventId) {
        return eventFormService.getManage(eventId);
    }

    @Operation(summary = "Guardar el formulario de inscripción")
    @SecurityRequirement(name = "bearerAuth")
    @PutMapping
    @PreAuthorize("hasAnyRole('ADMIN','CONTROL')")
    public EventFormResponse save(@PathVariable UUID eventId, @Valid @RequestBody EventFormRequest request) {
        return eventFormService.save(eventId, request);
    }
}