package com.zigzag.sizz.integration.k40;

import java.util.List;
import java.util.UUID;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scholarships/admin")
@SecurityRequirement(name = "bearerAuth")
public class GuideAttendanceAdminController {
    private final K40IntegrationService service;

    public GuideAttendanceAdminController(K40IntegrationService service) { this.service = service; }

    @GetMapping("/grants/{grantId}/attendance")
    @Operation(summary = "Consultar el historial diario de asistencia de una beca")
    public List<K40Responses.DailyAttendance> list(@PathVariable UUID grantId) { return service.list(grantId); }

    @PutMapping("/attendance/{attendanceId}/resolve")
    @Operation(summary = "Resolver una incidencia por falta de checada de salida",
            description = "Envía exitTime para calcular horas, o null para dejar el día con cero horas.")
    public K40Responses.DailyAttendance resolve(@PathVariable UUID attendanceId,
            @Valid @RequestBody K40Requests.IncidentResolution request, @AuthenticationPrincipal Jwt jwt) {
        return service.resolve(attendanceId, request.exitTime(), request.explanation(), UUID.fromString(jwt.getClaimAsString("uid")));
    }
}
