package com.zigzag.sizz.ticketboot.controller;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.security.access.prepost.PreAuthorize;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.Valid;

import com.zigzag.sizz.ticketboot.dto.PublicTicketResponse;
import com.zigzag.sizz.ticketboot.dto.SaleResponse;
import com.zigzag.sizz.ticketboot.service.SaleService;
import com.zigzag.sizz.ticketboot.service.GuideAccessService;
import com.zigzag.sizz.ticketboot.dto.GuideCapacityResponse;
import com.zigzag.sizz.ticketboot.dto.GuideAccessResponse;
import com.zigzag.sizz.ticketboot.dto.GuideTicketStateResponse;

@RestController
@RequestMapping("/api/public/tickets")
public class PublicTicketController {

    private final SaleService saleService;
    private final GuideAccessService guideAccessService;

    public PublicTicketController(SaleService saleService, GuideAccessService guideAccessService) {
        this.saleService = saleService;
        this.guideAccessService = guideAccessService;
    }

    @GetMapping("/{folio}")
    public PublicTicketResponse validate(@PathVariable String folio) {
        SaleResponse sale = saleService.getByFolio(folio);
        int visitors = sale.items().stream().mapToInt(item -> item.quantity()).sum();
        return new PublicTicketResponse(sale.folio(), visitors, sale.visitDate(), sale.status());
    }

    @GetMapping("/guide-capacity")
    @PreAuthorize("hasAnyRole('ADMIN', 'GUIDE')")
    public GuideCapacityResponse capacity() {
        return guideAccessService.capacity();
    }

    @GetMapping("/guide-access/{folio}")
    @PreAuthorize("hasAnyRole('ADMIN', 'GUIDE')")
    public GuideTicketStateResponse ticketState(@PathVariable String folio) {
        return guideAccessService.ticketState(folio);
    }

    @PostMapping("/guide-access")
    @PreAuthorize("hasAnyRole('ADMIN', 'GUIDE')")
    public GuideAccessResponse scan(@Valid @RequestBody GuideScanRequest request) {
        return guideAccessService.scan(request.folio(), request.visitors());
    }

    public record GuideScanRequest(@NotBlank String folio, Integer visitors) {}
}
