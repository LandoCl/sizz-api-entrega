package com.zigzag.sizz.scholarship.controller;

import java.util.List;
import java.util.UUID;
import com.zigzag.sizz.scholarship.api.ScholarshipResponses;
import com.zigzag.sizz.scholarship.service.ScholarshipMonthlyHoursService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scholarships/grants/{grantId}/months")
@SecurityRequirement(name = "bearerAuth")
public class ScholarshipMonthlyHoursController {
    private final ScholarshipMonthlyHoursService service;
    public ScholarshipMonthlyHoursController(ScholarshipMonthlyHoursService service) { this.service = service; }

    @GetMapping
    @Operation(summary = "Consultar mis horas mensuales", description = "Devuelve horas registradas, horas restantes y estimado del monto mensual de la beca autenticada.")
    public List<ScholarshipResponses.MonthlyHours> list(@PathVariable UUID grantId, @AuthenticationPrincipal Jwt jwt) {
        return service.listForStudent(grantId, UUID.fromString(jwt.getClaimAsString("uid")));
    }
}
