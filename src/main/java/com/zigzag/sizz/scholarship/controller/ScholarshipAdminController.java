package com.zigzag.sizz.scholarship.controller;

import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.api.ScholarshipRequests;
import com.zigzag.sizz.scholarship.api.ScholarshipResponses;
import com.zigzag.sizz.scholarship.service.ScholarshipService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scholarships")
@SecurityRequirement(name = "bearerAuth")
public class ScholarshipAdminController {

    private final ScholarshipService service;

    public ScholarshipAdminController(ScholarshipService service) {
        this.service = service;
    }

    @GetMapping("/periods")
    public List<ScholarshipResponses.Period> periods() { return service.listPeriods(); }

    @PostMapping("/periods")
    @ResponseStatus(HttpStatus.CREATED)
    public ScholarshipResponses.Period createPeriod(@Valid @RequestBody ScholarshipRequests.Period request) {
        return service.createPeriod(request);
    }

    @PutMapping("/periods/{id}/status")
    @Operation(summary = "Habilitar o deshabilitar periodo", description = "Conserva el historial; un periodo deshabilitado no puede usarse para nuevas convocatorias.")
    public ScholarshipResponses.Period periodStatus(@PathVariable UUID id, @Valid @RequestBody ScholarshipRequests.Active request) {
        return service.setPeriodActive(id, request.active());
    }

    @GetMapping("/categories")
    public List<ScholarshipResponses.Category> categories() { return service.listCategories(); }

    @PostMapping("/categories")
    @ResponseStatus(HttpStatus.CREATED)
    public ScholarshipResponses.Category createCategory(@Valid @RequestBody ScholarshipRequests.Category request) {
        return service.createCategory(request);
    }

    @PutMapping("/categories/{id}")
    public ScholarshipResponses.Category updateCategory(@PathVariable UUID id, @Valid @RequestBody ScholarshipRequests.Category request) {
        return service.updateCategory(id, request);
    }

    @GetMapping("/calls")
    public List<ScholarshipResponses.Call> calls() { return service.listCalls(); }

    @PostMapping("/calls")
    @ResponseStatus(HttpStatus.CREATED)
    public ScholarshipResponses.Call createCall(@Valid @RequestBody ScholarshipRequests.Call request) {
        return service.createCall(request);
    }

    @PutMapping("/calls/{id}")
    @Operation(summary = "Corregir convocatoria", description = "Permite corregir datos, modalidades y categorías en borrador o pausa. Conserva el periodo, formularios asignados y solicitudes existentes.")
    public ScholarshipResponses.Call updateCall(@PathVariable UUID id, @Valid @RequestBody ScholarshipRequests.UpdateCall request) {
        return service.updateCall(id, request);
    }

    @PutMapping("/calls/{id}/status")
    public ScholarshipResponses.Call updateStatus(@PathVariable UUID id, @Valid @RequestBody ScholarshipRequests.Status request) {
        return service.changeCallStatus(id, request);
    }

    @GetMapping("/calls/{id}/grants")
    @Operation(summary = "Listar becas otorgadas", description = "Devuelve los otorgamientos registrados para la convocatoria indicada.")
    public List<ScholarshipResponses.Grant> grants(@PathVariable UUID id) { return service.listGrants(id); }

    @PostMapping("/grants/{grantId}/monthly-estimates")
    @Operation(summary = "Calcular estimado mensual", description = "Calcula el monto estimado con las horas trabajadas. No registra pagos ni transfiere horas excedentes.")
    public ScholarshipResponses.MonthlyEstimate estimateMonth(@PathVariable UUID grantId,
            @Valid @RequestBody ScholarshipRequests.MonthlyEstimate request) {
        return service.estimateMonth(grantId, request);
    }

    @PostMapping("/calls/{id}/grants")
    @Operation(summary = "Otorgar una beca", description = "Asigna al alumno una categoría habilitada en la convocatoria cerrada y descuenta su compromiso del presupuesto disponible.")
    @ResponseStatus(HttpStatus.CREATED)
    public ScholarshipResponses.Grant award(@PathVariable UUID id, @Valid @RequestBody ScholarshipRequests.Grant request,
                                            @AuthenticationPrincipal Jwt jwt) {
        return service.award(id, request, UUID.fromString(jwt.getClaimAsString("uid")));
    }
}
