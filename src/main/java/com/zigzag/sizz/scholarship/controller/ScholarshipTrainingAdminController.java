package com.zigzag.sizz.scholarship.controller;

import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.api.EvaluationResponses;
import com.zigzag.sizz.scholarship.api.TrainingRequests;
import com.zigzag.sizz.scholarship.service.ScholarshipTrainingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scholarships/admin")
@SecurityRequirement(name = "bearerAuth")
public class ScholarshipTrainingAdminController {
    private final ScholarshipTrainingService service;
    public ScholarshipTrainingAdminController(ScholarshipTrainingService service) { this.service = service; }

    @GetMapping("/calls/{callId}/training-sessions")
    public List<EvaluationResponses.TrainingSession> sessions(@PathVariable UUID callId) { return service.list(callId); }

    @PostMapping("/calls/{callId}/training-sessions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Agregar sesión de capacitación", description = "Define su ponderación dentro del 30% de asistencia. Todas las sesiones de la convocatoria deben sumar 100%.")
    public EvaluationResponses.TrainingSession create(@PathVariable UUID callId, @Valid @RequestBody TrainingRequests.Session request) {
        return service.create(callId, request);
    }

    @PutMapping("/training-sessions/{sessionId}")
    public EvaluationResponses.TrainingSession update(@PathVariable UUID sessionId, @Valid @RequestBody TrainingRequests.Session request) {
        return service.update(sessionId, request);
    }

    @GetMapping("/training-sessions/{sessionId}/attendance")
    public List<EvaluationResponses.Attendance> attendance(@PathVariable UUID sessionId) { return service.attendance(sessionId); }

    @PostMapping("/training-sessions/{sessionId}/attendance/{studentId}")
    @Operation(summary = "Marcar alumno presente", description = "El pase solo registra presentes; la ausencia equivale a cero ponderación.")
    public EvaluationResponses.Attendance present(@PathVariable UUID sessionId, @PathVariable UUID studentId,
                                                   @AuthenticationPrincipal Jwt jwt) {
        return service.present(sessionId, studentId, UUID.fromString(jwt.getClaimAsString("uid")));
    }

    @DeleteMapping("/training-sessions/{sessionId}/attendance/{studentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void absent(@PathVariable UUID sessionId, @PathVariable UUID studentId) { service.absent(sessionId, studentId); }
}
