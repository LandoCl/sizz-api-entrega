package com.zigzag.sizz.portal.controller;

import com.zigzag.sizz.portal.dto.AvailabilityResponse;
import com.zigzag.sizz.portal.dto.PublicActivityResponse;
import com.zigzag.sizz.portal.service.PublicService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/portal")
public class PublicController {
    private final PublicService publicService;

    public PublicController(PublicService publicService) {
        this.publicService = publicService;
    }

    @GetMapping("/activities")
    @Operation(summary = "Lista las actividades publicadas")
    public List<PublicActivityResponse> getPublicActivities() {
        return publicService.getPublicActivities();
    }

    @GetMapping("/activities/{activityId}/availability")
    @Operation(summary = "Consultar horarios y cupos disponibles para una actividad en una fecha")
    public List<AvailabilityResponse> getAvailability(@PathVariable UUID activityId,
                                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)LocalDate date) {
        return publicService.getAvailability(activityId, date);
    }
}
