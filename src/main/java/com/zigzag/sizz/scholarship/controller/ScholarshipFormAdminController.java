package com.zigzag.sizz.scholarship.controller;

import java.util.List;
import java.util.UUID;

import com.zigzag.sizz.scholarship.api.DynamicFormRequests;
import com.zigzag.sizz.scholarship.api.DynamicFormResponses;
import com.zigzag.sizz.scholarship.service.DynamicFormService;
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
import com.zigzag.sizz.scholarship.api.ScholarshipRequests;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/scholarships")
@SecurityRequirement(name = "bearerAuth")
public class ScholarshipFormAdminController {
    private final DynamicFormService service;

    public ScholarshipFormAdminController(DynamicFormService service) { this.service = service; }

    @GetMapping("/forms")
    @Operation(summary = "Listar formularios dinámicos", description = "Incluye sus versiones y campos; los formularios se pueden reutilizar en varias convocatorias.")
    public List<DynamicFormResponses.Form> forms() { return service.listForms(); }

    @GetMapping("/forms/{id}")
    public DynamicFormResponses.Form form(@PathVariable UUID id) { return service.getForm(id); }

    @PutMapping("/forms/{id}/status")
    @Operation(summary = "Habilitar o deshabilitar formulario o examen", description = "Conserva versiones y asignaciones existentes; impide nuevas asignaciones mientras esté deshabilitado.")
    public DynamicFormResponses.Form status(@PathVariable UUID id, @Valid @RequestBody ScholarshipRequests.Active request) {
        return service.setActive(id, request.active());
    }

    @PostMapping("/forms")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear formulario dinámico", description = "Crea la primera versión. El ejemplo de solicitud combina textos, números, fechas, selecciones y archivos. Para FILE configura allowedFileTypes y maxFileBytes.",
            requestBody = @io.swagger.v3.oas.annotations.parameters.RequestBody(content = @io.swagger.v3.oas.annotations.media.Content(
                    examples = {
                            @io.swagger.v3.oas.annotations.media.ExampleObject(name = "Solicitud variada", value = """
                                    {
                                      "name": "Solicitud de beca",
                                      "purpose": "APPLICATION",
                                      "fields": [
                                        {"key":"nombre","label":"Nombre completo","type":"SHORT_TEXT","required":true,"sortOrder":0,"minLength":3,"maxLength":160},
                                        {"key":"motivos","label":"Motivos para solicitar la beca","type":"PARAGRAPH","required":true,"sortOrder":1,"maxLength":2000},
                                        {"key":"promedio","label":"Promedio","type":"NUMBER","required":true,"sortOrder":2,"minValue":0,"maxValue":10},
                                        {"key":"fecha_nacimiento","label":"Fecha de nacimiento","type":"DATE","required":true,"sortOrder":3},
                                        {"key":"correo","label":"Correo electrónico","type":"EMAIL","required":true,"sortOrder":4},
                                        {"key":"area","label":"Área de interés","type":"SINGLE_SELECT","required":true,"sortOrder":5,"options":[{"value":"ciencia","label":"Ciencia"},{"value":"arte","label":"Arte"}]},
                                        {"key":"talleres","label":"Talleres de interés","type":"MULTI_SELECT","required":false,"sortOrder":6,"options":[{"value":"agua","label":"Agua y aire"},{"value":"luz","label":"Luz"}]},
                                        {"key":"acepta","label":"Acepto las condiciones","type":"YES_NO","required":true,"sortOrder":7},
                                        {"key":"comprobante","label":"Comprobante de estudios","type":"FILE","required":true,"sortOrder":8,"allowedFileTypes":["PDF"],"maxFileBytes":10485760},
                                        {"key":"fotografia","label":"Fotografía","type":"FILE","required":false,"sortOrder":9,"allowedFileTypes":["IMAGE"],"maxFileBytes":3145728}
                                      ]
                                    }
                                    """),
                            @io.swagger.v3.oas.annotations.media.ExampleObject(name = "Evaluación tipo examen", value = """
                                    {
                                      "name": "Evaluación de ciencias",
                                      "purpose": "EXAM",
                                      "fields": [
                                        {"key":"pregunta_1","label":"¿Cuál es una fuente de energía renovable?","type":"SINGLE_SELECT","required":true,"sortOrder":0,"scoreWeight":2,"correctAnswer":"solar","options":[{"value":"solar","label":"Solar"},{"value":"carbon","label":"Carbón"}]},
                                        {"key":"pregunta_2","label":"La energía solar proviene del Sol","type":"YES_NO","required":true,"sortOrder":1,"scoreWeight":1,"correctAnswer":true}
                                      ]
                                    }
                                    """)
                    })))
    public DynamicFormResponses.Form create(@Valid @RequestBody DynamicFormRequests.Create request, @AuthenticationPrincipal Jwt jwt) {
        return service.create(request, UUID.fromString(jwt.getClaimAsString("uid")));
    }

    @PostMapping("/forms/{id}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Crear nueva versión de formulario", description = "La versión previa no cambia, por lo que sigue siendo segura para convocatorias ya configuradas.")
    public DynamicFormResponses.Form addVersion(@PathVariable UUID id, @Valid @RequestBody DynamicFormRequests.NewVersion request) {
        return service.addVersion(id, request);
    }

    @GetMapping("/calls/{callId}/forms")
    public List<DynamicFormResponses.CallForm> callForms(@PathVariable UUID callId) { return service.listCallForms(callId); }

    @PostMapping("/calls/{callId}/forms")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Asignar formulario a convocatoria", description = "Asigna solicitudes por modalidad o evaluaciones reutilizables a una convocatoria en borrador.")
    public DynamicFormResponses.CallForm assign(@PathVariable UUID callId, @Valid @RequestBody DynamicFormRequests.Assign request) {
        return service.assign(callId, request);
    }
}
