package com.zigzag.sizz.scholarship.controller;

import java.util.List;
import java.util.UUID;
import com.zigzag.sizz.scholarship.api.ScholarshipResponses;
import com.zigzag.sizz.scholarship.service.ScholarshipService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scholarships")
@SecurityRequirement(name = "bearerAuth")
public class ScholarshipStudentController {
    private final ScholarshipService service;
    public ScholarshipStudentController(ScholarshipService service) { this.service = service; }

    @GetMapping("/my-grants")
    @Operation(summary = "Consultar mis becas", description = "Devuelve únicamente las becas otorgadas al usuario autenticado, incluyendo el identificador para consultar sus horas mensuales.")
    public List<ScholarshipResponses.Grant> myGrants(@AuthenticationPrincipal Jwt jwt) {
        return service.listMyGrants(UUID.fromString(jwt.getClaimAsString("uid")));
    }
}
