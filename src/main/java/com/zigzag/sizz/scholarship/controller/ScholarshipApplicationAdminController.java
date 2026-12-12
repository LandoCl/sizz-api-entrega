package com.zigzag.sizz.scholarship.controller;

import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.api.ApplicationResponses;
import com.zigzag.sizz.scholarship.api.ApplicationReviewRequest;
import com.zigzag.sizz.scholarship.service.ScholarshipApplicationService;
import com.zigzag.sizz.scholarship.service.ScholarshipMeritService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scholarships/admin")
@SecurityRequirement(name = "bearerAuth")
public class ScholarshipApplicationAdminController {
    private final ScholarshipApplicationService service;
    private final ScholarshipMeritService merit;
    public ScholarshipApplicationAdminController(ScholarshipApplicationService service, ScholarshipMeritService merit) {
        this.service = service; this.merit = merit;
    }

    @GetMapping("/calls/{callId}/merit-list")
    @Operation(summary = "Calcular orden de mérito", description = "Ordena solicitudes validadas con todas las evaluaciones respondidas. Combina examen al 70% y asistencia ponderada al 30%; no aplica puntaje mínimo.")
    public com.zigzag.sizz.scholarship.api.EvaluationResponses.MeritList meritList(@PathVariable UUID callId) {
        return merit.list(callId);
    }

    @GetMapping("/calls/{callId}/applications")
    @Operation(summary = "Listar solicitudes de una convocatoria", description = "Incluye los datos capturados y el estado de revisión de cada documento.")
    public List<ApplicationResponses.AdminApplication> list(@PathVariable UUID callId) { return service.listForCall(callId); }

    @PutMapping("/applications/{applicationId}/files/{fileId}/review")
    @Operation(summary = "Revisar documento", description = "Rechazar requiere un comentario de corrección. La solicitud pasa a VALIDATED cuando todos los documentos obligatorios se aprueban.")
    public ApplicationResponses.Application review(@PathVariable UUID applicationId, @PathVariable UUID fileId,
                                                    @Valid @RequestBody ApplicationReviewRequest request) {
        return service.reviewFile(applicationId, fileId, request);
    }
}
