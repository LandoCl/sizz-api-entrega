package com.zigzag.sizz.scholarship.controller;

import java.util.List;
import java.util.UUID;
import com.zigzag.sizz.scholarship.api.MonthlyHoursRequests;
import com.zigzag.sizz.scholarship.api.ScholarshipResponses;
import com.zigzag.sizz.scholarship.service.ScholarshipMonthlyHoursService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scholarships/admin/grants/{grantId}/months")
@SecurityRequirement(name = "bearerAuth")
public class ScholarshipMonthlyHoursAdminController {
    private final ScholarshipMonthlyHoursService service;
    public ScholarshipMonthlyHoursAdminController(ScholarshipMonthlyHoursService service) { this.service = service; }

    @GetMapping
    public List<ScholarshipResponses.MonthlyHours> list(@PathVariable UUID grantId) { return service.list(grantId); }

    @PutMapping("/{monthNumber}/clock-hours")
    @Operation(summary = "Actualizar horas del checador", description = "Upsert idempotente para que la integración consulte o sincronice el acumulado del mes.")
    public ScholarshipResponses.MonthlyHours record(@PathVariable UUID grantId, @PathVariable int monthNumber,
            @Valid @RequestBody MonthlyHoursRequests.Hours request) {
        return service.recordClockHours(grantId, monthNumber, request.hours());
    }

    @PostMapping("/{monthNumber}/extra-hours")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Asignar horas extraordinarias", description = "Agrega horas autorizadas por actividades extracurriculares; se suman a las horas del mes.")
    public ScholarshipResponses.MonthlyHours extra(@PathVariable UUID grantId, @PathVariable int monthNumber,
            @Valid @RequestBody MonthlyHoursRequests.Hours request) {
        return service.addExtraHours(grantId, monthNumber, request.hours());
    }

    @PostMapping("/{monthNumber}/transfer-excess")
    @Operation(summary = "Transferir horas excedentes", description = "El administrador decide qué horas sobre el límite mensual pasan al mes inmediato siguiente; faltantes no se transfieren.")
    public ScholarshipResponses.MonthlyHours transfer(@PathVariable UUID grantId, @PathVariable int monthNumber,
            @Valid @RequestBody MonthlyHoursRequests.Hours request) {
        return service.transferExcess(grantId, monthNumber, request.hours());
    }
}
