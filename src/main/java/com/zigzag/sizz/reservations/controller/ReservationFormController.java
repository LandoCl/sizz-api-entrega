package com.zigzag.sizz.reservations.controller;

import com.zigzag.sizz.reservations.dto.ReservationFormRequests;
import com.zigzag.sizz.reservations.dto.ReservationFormResponses;
import com.zigzag.sizz.reservations.service.ReservationFormService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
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

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ReservationFormController {
    private final ReservationFormService forms;

    public ReservationFormController(ReservationFormService forms) {
        this.forms = forms;
    }

    @GetMapping("/reservation-forms/active")
    public ReservationFormResponses.Version getActiveForm(@RequestParam(required = false) UUID activityId) {
        return forms.active(activityId);
    }

    @GetMapping("/admin/reservation-forms")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ReservationFormResponses.Form> listForms() {
        return forms.list();
    }

    @GetMapping("/admin/reservation-forms/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ReservationFormResponses.Form getForm(@PathVariable UUID id) {
        return forms.get(id);
    }

    @PostMapping("/admin/reservation-forms")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationFormResponses.Form createForm(@Valid @RequestBody ReservationFormRequests.Form request,
                                                    @AuthenticationPrincipal Jwt jwt) {
        return forms.create(request, actorId(jwt));
    }

    @PutMapping("/admin/reservation-forms/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ReservationFormResponses.Form updateForm(@PathVariable UUID id,
                                                    @Valid @RequestBody ReservationFormRequests.Form request) {
        return forms.update(id, request);
    }

    @PostMapping("/admin/reservation-forms/{id}/publish")
    @PreAuthorize("hasRole('ADMIN')")
    public ReservationFormResponses.Form publishForm(@PathVariable UUID id) {
        return forms.publish(id);
    }

    @DeleteMapping("/admin/reservation-forms/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateForm(@PathVariable UUID id) {
        forms.setActive(id, false);
    }

    private UUID actorId(Jwt jwt) {
        if (jwt == null) return null;
        try { return UUID.fromString(jwt.getClaimAsString("uid")); }
        catch (IllegalArgumentException | NullPointerException exception) { return null; }
    }
}