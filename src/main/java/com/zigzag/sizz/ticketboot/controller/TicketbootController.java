package com.zigzag.sizz.ticketboot.controller;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;

import com.zigzag.sizz.ticketboot.dto.*;
import com.zigzag.sizz.ticketboot.service.SaleItemService;
import com.zigzag.sizz.ticketboot.service.SaleService;
import com.zigzag.sizz.ticketboot.service.ShiftService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/ticketboot")
@PreAuthorize("hasAnyRole('CASHIER', 'ADMIN')")
public class TicketbootController {

    private final ShiftService shiftService;
    private final SaleService saleService;
    private final SaleItemService saleItemService;

    public TicketbootController(ShiftService shiftService,
                                SaleService saleService,
                                SaleItemService saleItemService) {
        this.shiftService = shiftService;
        this.saleService = saleService;
        this.saleItemService = saleItemService;
    }

    //Shifts

    @PostMapping("/shifts")
    @ResponseStatus(HttpStatus.CREATED)
    public ShiftResponse openShift(@Valid @RequestBody ShiftRequest request,
                                   @AuthenticationPrincipal Jwt jwt,
                                   Authentication authentication) {
        return shiftService.openShift(request, actorId(jwt), isAdmin(authentication));
    }

    @GetMapping("/shifts/current")
    public ShiftResponse getCurrentShift(@RequestParam UUID cashierId,
                                         @AuthenticationPrincipal Jwt jwt,
                                         Authentication authentication) {
        return shiftService.getCurrentShift(cashierId, actorId(jwt), isAdmin(authentication));
    }

    @GetMapping("/shifts/{id}/summary")
    public ShiftSummaryResponse getShiftSummary(@PathVariable UUID id,
                                                @AuthenticationPrincipal Jwt jwt,
                                                Authentication authentication) {
        return shiftService.getSummary(id, actorId(jwt), isAdmin(authentication));
    }

    @PostMapping("/shifts/{id}/close")
    public ShiftSummaryResponse closeShift(@PathVariable UUID id,
                                           @Valid @RequestBody CloseShiftRequest request,
                                           @AuthenticationPrincipal Jwt jwt,
                                           Authentication authentication) {
        return shiftService.closeShift(id, request, actorId(jwt), isAdmin(authentication));
    }

    //Sales

    @PostMapping("/sales")
    @ResponseStatus(HttpStatus.CREATED)
    public SaleResponse createSale(@Valid @RequestBody SaleRequest request,
                                   @AuthenticationPrincipal Jwt jwt,
                                   Authentication authentication) {
        return saleService.createSale(request, actorId(jwt), isAdmin(authentication));
    }

    @GetMapping("/sales")
    public Page<SaleResponse> searchSales(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) String status,
            Pageable pageable) {
        return saleService.search(date, status, pageable);
    }

    @GetMapping("/sales/{folio}")
    public SaleResponse getSaleByFolio(@PathVariable String folio) {
        return saleService.getByFolio(folio);
    }

    @GetMapping("/sales/{folio}/items")
    public List<SaleItemResponse> getSaleItems(@PathVariable String folio) {
        return saleItemService.getByFolio(folio);
    }

   @PostMapping("/sales/{folio}/cancel")
    public SaleResponse cancelSale(@PathVariable String folio,
                                   @Valid @RequestBody CancelSaleRequest request,
                                   @AuthenticationPrincipal Jwt jwt,
                                   Authentication authentication) {
        return saleService.cancelSale(folio, request, actorId(jwt), isAdmin(authentication));
    }

    // Identidad autenticada
    private static UUID actorId(Jwt jwt) {
        try {
            return UUID.fromString(jwt.getClaimAsString("uid"));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new AccessDeniedException("Token without a valid uid");
        }
    }

    private static boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_ADMIN"));
    }

}