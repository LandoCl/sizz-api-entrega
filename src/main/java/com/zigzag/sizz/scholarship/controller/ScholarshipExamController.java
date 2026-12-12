package com.zigzag.sizz.scholarship.controller;

import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.api.EvaluationRequests;
import com.zigzag.sizz.scholarship.api.EvaluationResponses;
import com.zigzag.sizz.scholarship.service.ScholarshipExamService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scholarships/applications/{applicationId}/exams")
@SecurityRequirement(name = "bearerAuth")
public class ScholarshipExamController {
    private final ScholarshipExamService service;
    public ScholarshipExamController(ScholarshipExamService service) { this.service = service; }

    @GetMapping
    @Operation(summary = "Ver evaluaciones asignadas a mi solicitud", description = "Solo están disponibles después de validar los documentos. Nunca incluye las respuestas correctas.")
    public List<EvaluationResponses.Exam> available(@PathVariable UUID applicationId, @AuthenticationPrincipal Jwt jwt) {
        return service.available(applicationId, userId(jwt));
    }

    @PostMapping("/{formVersionId}")
    @Operation(summary = "Contestar examen", description = "Se califica automáticamente y solo permite un intento por examen asignado.")
    public EvaluationResponses.Exam submit(@PathVariable UUID applicationId, @PathVariable UUID formVersionId,
            @Valid @RequestBody EvaluationRequests.Exam request, @AuthenticationPrincipal Jwt jwt) {
        return service.submit(applicationId, formVersionId, request, userId(jwt));
    }
    private UUID userId(Jwt jwt) { return UUID.fromString(jwt.getClaimAsString("uid")); }
}
