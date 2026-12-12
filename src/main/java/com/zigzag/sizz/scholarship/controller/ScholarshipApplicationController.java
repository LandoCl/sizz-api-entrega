package com.zigzag.sizz.scholarship.controller;

import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.api.ApplicationRequests;
import com.zigzag.sizz.scholarship.api.ApplicationResponses;
import com.zigzag.sizz.scholarship.service.ScholarshipApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/scholarships")
@SecurityRequirement(name = "bearerAuth")
public class ScholarshipApplicationController {
    private final ScholarshipApplicationService service;
    public ScholarshipApplicationController(ScholarshipApplicationService service) { this.service = service; }

    @GetMapping("/public-calls")
    @Operation(summary = "Consultar convocatorias abiertas", description = "Consulta pública de fechas, periodos y modalidades; no devuelve historial ni solicitudes personales.", security = {})
    public List<ApplicationResponses.PublicCall> publicCalls() { return service.publicCalls(); }

    @GetMapping("/open-calls")
    @Operation(summary = "Listar convocatorias abiertas para el alumno", description = "Calcula si corresponde nuevo ingreso o renovación y entrega la versión de formulario que debe llenar.")
    public List<ApplicationResponses.OpenCall> openCalls(@AuthenticationPrincipal Jwt jwt) {
        return service.openCalls(userId(jwt));
    }

    @GetMapping("/applications/mine")
    public List<ApplicationResponses.Application> mine(@AuthenticationPrincipal Jwt jwt) { return service.mine(userId(jwt)); }

    @PostMapping("/applications")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Iniciar solicitud de beca", description = "El servidor determina la modalidad y congela el formulario asignado a la convocatoria.")
    public ApplicationResponses.Application create(@Valid @RequestBody ApplicationRequests.Create request, @AuthenticationPrincipal Jwt jwt) {
        return service.create(request, userId(jwt));
    }

    @GetMapping("/applications/{id}")
    public ApplicationResponses.Application get(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.getMine(id, userId(jwt));
    }

    @PutMapping("/applications/{id}/answers")
    @Operation(summary = "Guardar respuestas del formulario", description = "Las respuestas se validan contra los tipos, límites y opciones de la versión asignada.")
    public ApplicationResponses.Application answers(@PathVariable UUID id, @Valid @RequestBody ApplicationRequests.Answers request,
                                                     @AuthenticationPrincipal Jwt jwt) {
        return service.saveAnswers(id, request, userId(jwt));
    }

    @PostMapping("/applications/{id}/files/{fieldKey}")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cargar documento(s) de solicitud", description = "Admite uno o múltiples archivos (PDF o imagen según el campo). Valida la firma real del archivo. Máximo 20 MB por archivo.")
    public List<ApplicationResponses.File> upload(@PathVariable UUID id, @PathVariable String fieldKey,
                                                  @RequestParam(value = "file", required = false) MultipartFile file,
                                                  @RequestParam(value = "files", required = false) List<MultipartFile> files,
                                                  @RequestParam(value = "replace", defaultValue = "true") boolean replace,
                                                  @AuthenticationPrincipal Jwt jwt) {
        if (files != null && !files.isEmpty()) {
            return service.uploadMultiple(id, fieldKey, files, userId(jwt));
        }
        if (file != null && !file.isEmpty()) {
            return List.of(service.upload(id, fieldKey, file, userId(jwt), replace));
        }
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Selecciona al menos un archivo para cargar");
    }

    @GetMapping("/applications/{id}/files/{fileId}")
    @Operation(summary = "Descargar o visualizar documento de solicitud", description = "Envía el archivo para visualización nativa en el navegador (inline).")
    public ResponseEntity<Resource> download(@PathVariable UUID id, @PathVariable UUID fileId, @AuthenticationPrincipal Jwt jwt) {
        var role = jwt.getClaimAsString("role");
        return service.download(id, fileId, userId(jwt),
                "ADMIN".equals(role) || "SCHOLARSHIP_MANAGER".equals(role));
    }

    @GetMapping("/applications/{id}/files/{fileId}/view")
    @Operation(summary = "Visualizar documento de solicitud", description = "Envía el archivo para visualización nativa en el navegador (inline).")
    public ResponseEntity<Resource> view(@PathVariable UUID id, @PathVariable UUID fileId, @AuthenticationPrincipal Jwt jwt) {
        var role = jwt.getClaimAsString("role");
        return service.view(id, fileId, userId(jwt),
                "ADMIN".equals(role) || "SCHOLARSHIP_MANAGER".equals(role));
    }

    @DeleteMapping("/applications/{id}/files/{fileId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Eliminar documento de solicitud", description = "Elimina un archivo específico de la solicitud.")
    public void deleteFile(@PathVariable UUID id, @PathVariable UUID fileId, @AuthenticationPrincipal Jwt jwt) {
        service.deleteFile(id, fileId, userId(jwt));
    }

    @PostMapping("/applications/{id}/submit")
    @Operation(summary = "Enviar solicitud", description = "Requiere respuestas y documentos de todos los campos obligatorios. Se permiten correcciones hasta el cierre.")
    public ApplicationResponses.Application submit(@PathVariable UUID id, @AuthenticationPrincipal Jwt jwt) {
        return service.submit(id, userId(jwt));
    }

    private UUID userId(Jwt jwt) { return UUID.fromString(jwt.getClaimAsString("uid")); }
}
