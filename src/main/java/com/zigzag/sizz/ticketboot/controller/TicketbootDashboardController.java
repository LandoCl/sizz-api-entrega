package com.zigzag.sizz.ticketboot.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.zigzag.sizz.ticketboot.dto.TicketbootDashboardResponse;
import com.zigzag.sizz.ticketboot.dto.TicketbootRegistrationPaymentRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootRegistrationResponse;
import com.zigzag.sizz.ticketboot.dto.TicketbootShiftRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootShiftResponse;
import com.zigzag.sizz.ticketboot.dto.TicketbootShiftClosingRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootShiftSummaryResponse;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleCancelRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleCancellationRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleHistoryResponse;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleResponse;
import com.zigzag.sizz.ticketboot.service.RegistrationPaymentService;
import com.zigzag.sizz.ticketboot.service.TicketbootDashboardService;
import com.zigzag.sizz.ticketboot.service.TicketbootSaleService;

@RestController
@RequestMapping("/api/ticketboot/dashboard")
public class TicketbootDashboardController {

    private final TicketbootDashboardService dashboardService;
    private final TicketbootSaleService saleService;
    private final RegistrationPaymentService registrationPaymentService;

    public TicketbootDashboardController(
            TicketbootDashboardService dashboardService,
            TicketbootSaleService saleService,
            RegistrationPaymentService registrationPaymentService) {
        this.dashboardService = dashboardService;
        this.saleService = saleService;
        this.registrationPaymentService = registrationPaymentService;
    }

    @GetMapping
    public TicketbootDashboardResponse getDashboard(@AuthenticationPrincipal Jwt jwt) {
        UUID cashierId = UUID.fromString(jwt.getClaimAsString("uid"));
        return dashboardService.getDashboard(cashierId, LocalDate.now());
    }

    @PostMapping("/shifts")
    public ResponseEntity<TicketbootShiftResponse> openShift(
            @Valid @RequestBody TicketbootShiftRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID cashierId = UUID.fromString(jwt.getClaimAsString("uid"));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(dashboardService.openShift(cashierId, request));
    }

    @GetMapping("/shifts/{shiftId}/summary")
    public TicketbootShiftSummaryResponse getShiftSummary(
            @PathVariable UUID shiftId,
            @AuthenticationPrincipal Jwt jwt) {
        UUID cashierId = UUID.fromString(jwt.getClaimAsString("uid"));
        return dashboardService.getShiftSummary(cashierId, shiftId);
    }

    @PatchMapping("/shifts/{shiftId}/close")
    public TicketbootShiftSummaryResponse closeShift(
            @PathVariable UUID shiftId,
            @Valid @RequestBody TicketbootShiftClosingRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID cashierId = UUID.fromString(jwt.getClaimAsString("uid"));
        return dashboardService.closeShift(cashierId, shiftId, request);
    }

    @GetMapping("/sales")
    public List<TicketbootSaleHistoryResponse> getSales(@AuthenticationPrincipal Jwt jwt) {
        UUID cashierId = UUID.fromString(jwt.getClaimAsString("uid"));
        String role = jwt.getClaimAsString("role");
        return saleService.getSales(cashierId, "ADMIN".equals(role) || "GUIDE".equals(role));
    }

    @PostMapping("/sales")
    public ResponseEntity<TicketbootSaleResponse> createSale(
            @Valid @RequestBody TicketbootSaleRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID cashierId = UUID.fromString(jwt.getClaimAsString("uid"));
        return ResponseEntity.status(HttpStatus.CREATED).body(saleService.createSale(cashierId, request));
    }

    @PostMapping("/sales/cancellations")
    public ResponseEntity<TicketbootSaleResponse> createCancellation(
            @Valid @RequestBody TicketbootSaleCancellationRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID cashierId = UUID.fromString(jwt.getClaimAsString("uid"));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(saleService.createCancellation(cashierId, request));
    }

    @PatchMapping("/sales/{folio}/cancel")
    public TicketbootSaleResponse cancelSale(
            @PathVariable String folio,
            @Valid @RequestBody TicketbootSaleCancelRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID cashierId = UUID.fromString(jwt.getClaimAsString("uid"));
            boolean administrator = "ADMIN".equals(jwt.getClaimAsString("role"));
            return saleService.cancelSale(cashierId, folio, request, administrator);
    }

    // Inscripciones a eventos con costo
    @GetMapping("/registrations/{folio}")
    public TicketbootRegistrationResponse getRegistration(@PathVariable String folio) {
        return registrationPaymentService.find(folio);
    }

    @PostMapping("/registrations/{folio}/payment")
    public ResponseEntity<TicketbootSaleResponse> payRegistration(
            @PathVariable String folio,
            @Valid @RequestBody TicketbootRegistrationPaymentRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        UUID cashierId = UUID.fromString(jwt.getClaimAsString("uid"));
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(registrationPaymentService.pay(cashierId, folio, request));
    }
}
