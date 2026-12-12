package com.zigzag.sizz.integration.k40;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/internal/k40")
@SecurityRequirement(name = "k40ApiKey")
public class K40InternalController {
    private final K40ApiKey apiKey;
    private final K40IntegrationService service;

    public K40InternalController(K40ApiKey apiKey, K40IntegrationService service) {
        this.apiKey = apiKey; this.service = service;
    }

    @GetMapping("/pending-guides")
    @Operation(summary = "Consultar guías pendientes de alta en la K40")
    public List<K40Responses.PendingGuide> pendingGuides(@RequestHeader(value = "X-K40-Key", required = false) String key) {
        apiKey.requireValid(key);
        return service.pendingGuides();
    }

    @GetMapping("/active-guides")
    @Operation(summary = "Listar guías con beca activa para consultar sus checadas en la fecha indicada")
    public List<K40Responses.ActiveGuide> activeGuides(@RequestHeader(value = "X-K40-Key", required = false) String key,
                                                       @RequestParam LocalDate date) {
        apiKey.requireValid(key);
        return service.activeGuides(date);
    }

    @PostMapping("/guides/{studentId}/enrollment")
    @Operation(summary = "Guardar el ID asignado por la K40 al dar de alta un guía")
    public K40Responses.Enrollment enroll(@RequestHeader(value = "X-K40-Key", required = false) String key, @PathVariable UUID studentId,
                                           @Valid @RequestBody K40Requests.Enrollment request) {
        apiKey.requireValid(key);
        return service.assignTerminalId(studentId, request.terminalUserId());
    }

    @PostMapping("/attendance")
    @Operation(summary = "Reportar las checadas diarias de un guía desde el host del conector",
            description = "Procesa la primera y última marca; sin marcas registra cero horas y con una marca genera una incidencia.")
    public K40Responses.DailyAttendance attendance(@RequestHeader(value = "X-K40-Key", required = false) String key,
                                                    @Valid @RequestBody K40Requests.DailyPunches request) {
        apiKey.requireValid(key);
        return service.recordDaily(request);
    }
}
