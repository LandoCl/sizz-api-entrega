package com.zigzag.sizz.reservations.controller;

import com.zigzag.sizz.reservations.dto.*;
import com.zigzag.sizz.reservations.model.ReservationStatus;
import com.zigzag.sizz.reservations.service.ReservationService;
import com.zigzag.sizz.reservations.service.ScheduleTemplateService;
import com.zigzag.sizz.reservations.service.TimeSlotService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class ReservationController {

    private final ReservationService reservationService;
    private final ScheduleTemplateService scheduleTemplateService;
    private final TimeSlotService timeSlotService;

    public ReservationController(ReservationService reservationService,
                                 ScheduleTemplateService scheduleTemplateService,
                                 TimeSlotService timeSlotService) {
        this.reservationService = reservationService;
        this.scheduleTemplateService = scheduleTemplateService;
        this.timeSlotService = timeSlotService;
    }

    // ── Reservations ─────────────────────────────────────────────────────────

    @PostMapping("/reservations")
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse createReservation(@Valid @RequestBody ReservationRequest request,
                                                 @AuthenticationPrincipal Jwt jwt) {
        return reservationService.createReservation(request, actorId(jwt));
    }

    // Tarea 4: Listado global solo para roles autorizados
    @GetMapping("/reservations")
    @PreAuthorize("hasAnyRole('ADMIN', 'SCHOLARSHIP_MANAGER', 'REPORT')")
    public Page<ReservationResponse> listReservations(
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) UUID activityId,
            @RequestParam(required = false) com.zigzag.sizz.reservations.model.RequesterType requesterType,
            @RequestParam(required = false) String search,
            @PageableDefault(size = 20) Pageable pageable) {
        return reservationService.listReservations(status, fromDate, toDate, activityId, requesterType, search, pageable);
    }

    // Tarea 4: Consulta por ID valida propiedad o rol autorizado
    @GetMapping("/reservations/{id}")
    public ReservationResponse getReservationById(@PathVariable UUID id,
                                                   @AuthenticationPrincipal Jwt jwt) {
        UUID uid = actorId(jwt);
        return reservationService.getById(id, uid);
    }

    // Tarea 4: Consulta por folio valida propiedad o rol autorizado
    @GetMapping("/reservations/folio/{folio}")
    public ReservationResponse getReservationByFolio(@PathVariable String folio,
                                                      @AuthenticationPrincipal Jwt jwt) {
        UUID uid = actorId(jwt);
        return reservationService.getByFolio(folio, uid);
    }

    @GetMapping("/reservations/my-reservations")
    public Page<ReservationResponse> getMyReservations(@AuthenticationPrincipal Jwt jwt,
                                                         @PageableDefault(size = 20) Pageable pageable) {
        return reservationService.listMine(actorId(jwt), pageable);
    }

    @GetMapping("/reservations/{id}/answers")
    public ReservationFormResponses.Answers getReservationAnswers(@PathVariable UUID id,
                                                                   @AuthenticationPrincipal Jwt jwt) {
        return reservationService.getAnswers(id, actorId(jwt));
    }

    @PatchMapping("/reservations/{id}")
    public ReservationResponse updateReservation(@PathVariable UUID id,
                                                 @Valid @RequestBody ReservationUpdateRequest request,
                                                 @AuthenticationPrincipal Jwt jwt) {
        return reservationService.updateReservation(id, request, actorId(jwt));
    }

    @PostMapping("/reservations/{id}/cancel")
    public ReservationResponse cancelReservation(@PathVariable UUID id,
                                                 @Valid @RequestBody CancelReservationRequest request,
                                                 @AuthenticationPrincipal Jwt jwt) {
        return reservationService.cancelOwn(id, request.reason(), actorId(jwt));
    }

    @PostMapping("/reservations/{id}/reschedule")
    public ReservationResponse rescheduleReservation(@PathVariable UUID id,
                                                     @Valid @RequestBody RescheduleReservationRequest request,
                                                     @AuthenticationPrincipal Jwt jwt) {
        return reservationService.reschedule(id, request, actorId(jwt));
    }

    @GetMapping("/reservations/{id}/letter-discount")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<ReservationLetterDiscountResponse> getLetterDiscount(@PathVariable UUID id) {
        return reservationService.getLetterDiscount(id)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping(value = "/reservations/{id}/letter-discount", consumes = "application/json")
    @PreAuthorize("hasRole('ADMIN')")
    public ReservationLetterDiscountResponse authorizeLetterDiscount(@PathVariable UUID id,
            @Valid @RequestBody ReservationLetterDiscountRequest request, @AuthenticationPrincipal Jwt jwt) {
        return reservationService.authorizeLetterDiscount(id, request, actorId(jwt));
    }

    @PutMapping(value = "/reservations/{id}/letter-discount", consumes = "multipart/form-data")
    @PreAuthorize("hasRole('ADMIN')")
    public ReservationLetterDiscountResponse uploadDiscount(@PathVariable UUID id,
            @RequestParam MultipartFile file, @RequestParam int percentage,
            @RequestParam boolean letterVerified, @AuthenticationPrincipal Jwt jwt) {
        return reservationService.authorizeUploadedLetter(id, file, percentage, letterVerified, actorId(jwt));
    }

    public record AssignResponsibleRequest(UUID userId) {}

    @PatchMapping("/reservations/{id}/responsible")
    @PreAuthorize("hasRole('ADMIN')")
    public ReservationResponse assignResponsible(@PathVariable UUID id,
                                                  @RequestBody AssignResponsibleRequest request,
                                                  @AuthenticationPrincipal Jwt jwt) {
        return reservationService.assignResponsible(id, request.userId(), actorId(jwt));
    }

    // Tarea 4: Cambio de estado solo para roles autorizados
    @PatchMapping("/reservations/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN', 'SCHOLARSHIP_MANAGER', 'CONTROL')")
    public ReservationResponse updateReservationStatus(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateReservationStatusRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return reservationService.updateStatus(id, request, actorId(jwt));
    }

    // Tarea 4: Historial valida propiedad o rol autorizado
    @GetMapping("/reservations/{id}/history")
    public List<ReservationHistoryResponse> getReservationHistory(@PathVariable UUID id,
                                                                   @AuthenticationPrincipal Jwt jwt) {
        UUID uid = actorId(jwt);
        return reservationService.getHistory(id, uid);
    }

    @GetMapping("/reservations/{id}/notifications")
    public List<ReservationNotificationResponse> getReservationNotifications(@PathVariable UUID id,
                                                                             @AuthenticationPrincipal Jwt jwt) {
        return reservationService.getNotifications(id, actorId(jwt));
    }

    @GetMapping("/admin/reservations/{id}/notifications")
    @PreAuthorize("hasRole('ADMIN')")
    public List<ReservationAdminNotificationResponse> getAdminReservationNotifications(@PathVariable UUID id,
                                                                                       @AuthenticationPrincipal Jwt jwt) {
        return reservationService.getAdminNotifications(id, actorId(jwt));
    }

    @PostMapping("/admin/reservation-notifications/{notificationId}/retry")
    @PreAuthorize("hasRole('ADMIN')")
    public ReservationNotificationResponse retryNotification(@PathVariable UUID notificationId) {
        return reservationService.retryNotification(notificationId);
    }

    // ── Schedule Templates ───────────────────────────────────────────────────

    @GetMapping("/schedule-templates")
    public List<ScheduleTemplateResponse> getAllTemplates() {
        return scheduleTemplateService.getAllTemplates();
    }

    @GetMapping("/schedule-templates/{id}")
    public ScheduleTemplateResponse getTemplateById(@PathVariable UUID id) {
        return scheduleTemplateService.getTemplateById(id);
    }

    @GetMapping("/schedule-templates/activity/{activityId}")
    public List<ScheduleTemplateResponse> getTemplatesByActivity(@PathVariable UUID activityId) {
        return scheduleTemplateService.getByActivity(activityId);
    }

    @PostMapping("/schedule-templates")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN')")
    public ScheduleTemplateResponse createTemplate(@Valid @RequestBody ScheduleTemplateRequest request) {
        return scheduleTemplateService.createTemplate(request);
    }

    @PutMapping("/schedule-templates/{id}")
    @PreAuthorize("hasAnyRole('ADMIN')")
    public ScheduleTemplateResponse updateTemplate(@PathVariable UUID id,
                                                   @Valid @RequestBody ScheduleTemplateRequest request) {
        return scheduleTemplateService.updateTemplate(id, request);
    }

    @DeleteMapping("/schedule-templates/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAnyRole('ADMIN')")
    public void deactivateTemplate(@PathVariable UUID id) {
        scheduleTemplateService.deactivateTemplate(id);
    }

    // ── Time Slots & Availability ────────────────────────────────────────────

    @GetMapping("/time-slots/availability")
    public List<AvailabilityResponse> getAvailability(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return timeSlotService.getAvailability(date);
    }

    @GetMapping("/time-slots")
    public List<AvailabilityResponse> getSlots(
            @RequestParam(required = false) UUID activityId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {
        return timeSlotService.getSlotsBetween(activityId, fromDate, toDate);
    }

    @PostMapping("/time-slots/generate")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ADMIN')")
    public List<AvailabilityResponse> generateSlots(
            @RequestParam UUID templateId,
            @Valid @RequestBody GenerateSlotsRequest request) {
        return timeSlotService.generateSlots(templateId, request.fromDate(), request.toDate());
    }

    @PostMapping("/time-slots/exceptions")
    @PreAuthorize("hasRole('ADMIN')")
    @ResponseStatus(HttpStatus.CREATED)
    public AvailabilityResponse createTimeSlotException(@Valid @RequestBody TimeSlotExceptionRequest request,
                                                        @AuthenticationPrincipal Jwt jwt) {
        return timeSlotService.createException(request, actorId(jwt));
    }

    @PostMapping("/time-slots/closures")
    @PreAuthorize("hasRole('ADMIN')")
    public List<AvailabilityResponse> closeTimeSlotRange(@Valid @RequestBody TimeSlotClosureRequest request,
                                                         @AuthenticationPrincipal Jwt jwt) {
        return timeSlotService.closeRange(request, actorId(jwt));
    }

    @PatchMapping("/time-slots/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public AvailabilityResponse updateTimeSlot(@PathVariable UUID id,
                                               @Valid @RequestBody TimeSlotUpdateRequest request,
                                               @AuthenticationPrincipal Jwt jwt) {
        return timeSlotService.updateSlot(id, request, actorId(jwt));
    }

    @PatchMapping("/time-slots/{id}/status")
    @PreAuthorize("hasAnyRole('ADMIN')")
    public AvailabilityResponse updateTimeSlotStatus(
            @PathVariable UUID id,
            @RequestParam String status,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal Jwt jwt) {
        return timeSlotService.updateSlotStatus(id, status, actorId(jwt), reason);
    }

    @GetMapping("/time-slots/{id}/history")
    @PreAuthorize("hasRole('ADMIN')")
    public List<TimeSlotAuditResponse> getTimeSlotHistory(@PathVariable UUID id) {
        return timeSlotService.getHistory(id);
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private static UUID actorId(Jwt jwt) {
        if (jwt == null) return null;
        try {
            return UUID.fromString(jwt.getClaimAsString("uid"));
        } catch (IllegalArgumentException | NullPointerException e) {
            return null;
        }
    }

}
