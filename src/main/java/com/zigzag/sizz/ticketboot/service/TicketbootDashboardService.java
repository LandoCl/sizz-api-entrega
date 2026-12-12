package com.zigzag.sizz.ticketboot.service;

import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.zigzag.sizz.ticketboot.dto.TicketbootDashboardResponse;
import com.zigzag.sizz.ticketboot.dto.TicketbootDashboardResponse.ActiveShift;
import com.zigzag.sizz.ticketboot.dto.TicketbootShiftClosingRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootShiftRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootShiftResponse;
import com.zigzag.sizz.ticketboot.dto.TicketbootShiftSummaryResponse;
import com.zigzag.sizz.ticketboot.dto.TicketbootShiftSummaryResponse.Sale;
import com.zigzag.sizz.ticketboot.dto.TicketbootShiftSummaryResponse.TicketCategory;
import com.zigzag.sizz.ticketboot.model.TicketbootRefund;
import com.zigzag.sizz.ticketboot.model.TicketbootSale;
import com.zigzag.sizz.ticketboot.model.TicketbootSaleItem;
import com.zigzag.sizz.ticketboot.model.TicketbootShift;
import com.zigzag.sizz.ticketboot.repository.TicketbootSaleItemRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootSaleRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootRefundRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootShiftRepository;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;

@Service
public class TicketbootDashboardService {

    private final TicketbootShiftRepository shiftRepository;
    private final TicketbootSaleRepository saleRepository;
    private final TicketbootSaleItemRepository saleItemRepository;
    private final TicketbootRefundRepository refundRepository;
    private final UserRepository userRepository;

    public TicketbootDashboardService(
            TicketbootShiftRepository shiftRepository,
            TicketbootSaleRepository saleRepository,
            TicketbootSaleItemRepository saleItemRepository,
            TicketbootRefundRepository refundRepository,
            UserRepository userRepository) {
        this.shiftRepository = shiftRepository;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.refundRepository = refundRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public TicketbootDashboardResponse getDashboard(UUID cashierId, LocalDate today) {
        TicketbootShift shift = shiftRepository
                .findFirstByCashier_IdAndStatusOrderByOpenedAtDesc(cashierId, "OPEN")
                .orElse(null);
        ActiveShift activeShift = shift == null ? null : toActiveShift(shift);
        ShiftTotals totals = shift == null ? ShiftTotals.empty() : getShiftTotals(shift.getId());
        long visitorsToday = saleItemRepository.findBySale_VisitDateAndSale_Status(today, "COMPLETED")
                .stream()
                .mapToLong(TicketbootSaleItem::getQuantity)
                .sum();

        return new TicketbootDashboardResponse(
                activeShift,
                totals.salesTotal(),
                totals.salesCount(),
                totals.ticketCount(),
                activeShift == null
                        ? 0
                        : Math.subtractExact(
                                Math.addExact(activeShift.openingAmount(), totals.cashSales()),
                                totals.cashRefunds()),
                totals.cardPayments(),
                totals.cardPaymentCount(),
                visitorsToday
        );
    }

    @Transactional
    public TicketbootShiftResponse openShift(UUID cashierId, TicketbootShiftRequest request) {
        User cashier = userRepository.findFirstById(cashierId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "La sesión del cajero ya no es válida."));

        if (shiftRepository.existsByCashier_IdAndStatus(cashierId, "OPEN")) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya tienes un turno abierto.");
        }

        TicketbootShift shift = shiftRepository.save(
                new TicketbootShift(cashier, request.openingAmount(), request.notes()));
        return new TicketbootShiftResponse(
                shift.getId(),
                shift.getStatus(),
                cashierName(shift.getCashier()),
                shift.getOpenedAt(),
                shift.getOpeningAmount()
        );
    }

    @Transactional(readOnly = true)
    public TicketbootShiftSummaryResponse getShiftSummary(UUID cashierId, UUID shiftId) {
        return createShiftSummary(findShift(cashierId, shiftId, false));
    }

    @Transactional
    public TicketbootShiftSummaryResponse closeShift(
            UUID cashierId,
            UUID shiftId,
            TicketbootShiftClosingRequest request) {
        TicketbootShift shift = findShift(cashierId, shiftId, true);
        if (!"OPEN".equals(shift.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El turno ya está cerrado.");
        }

        Instant closedAt = Instant.now();
        shift.close(closedAt, request.countedAmount(), request.notes());
        shiftRepository.save(shift);
        return createShiftSummary(shift);
    }

    private TicketbootShift findShift(UUID cashierId, UUID shiftId, boolean lock) {
        TicketbootShift shift = (lock
                ? shiftRepository.findFirstByIdAndCashier_Id(shiftId, cashierId)
                : shiftRepository.findByIdAndCashier_Id(shiftId, cashierId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró el turno."));
        cashierName(shift.getCashier());
        return shift;
    }

    private TicketbootShiftSummaryResponse createShiftSummary(TicketbootShift shift) {
        List<TicketbootSale> shiftSales = saleRepository.findByShift_IdOrderByCreatedAtAscFolioAsc(shift.getId());
        List<TicketbootSaleItem> shiftItems = saleItemRepository.findBySale_Shift_Id(shift.getId());
        Set<UUID> refundedSaleIds = getRefundedSaleIds(shiftSales);
        Map<UUID, Long> ticketCounts = new LinkedHashMap<>();
        Map<String, Long> categoryCounts = new LinkedHashMap<>();
        for (TicketbootSaleItem item : shiftItems) {
            UUID saleId = item.getSale().getId();
            ticketCounts.merge(saleId, (long) item.getQuantity(), Long::sum);
            if ("COMPLETED".equals(item.getSale().getStatus())) {
                String category = item.getVisitorType() == null ? "Público general" : item.getVisitorType().getName();
                categoryCounts.merge(category, (long) item.getQuantity(), Long::sum);
            }
        }

        Map<UUID, com.zigzag.sizz.ticketboot.dto.TicketbootRefundResponse> saleRefunds =
                refundRepository.findByShift_Id(shift.getId()).stream()
                        .collect(java.util.stream.Collectors.toMap(
                                refund -> refund.getSale().getId(), this::toRefundResponse));
        List<Sale> sales = shiftSales.stream()
                .map(sale -> toSale(sale, ticketCounts.getOrDefault(sale.getId(), 0L),
                        saleRefunds.get(sale.getId())))
                .toList();
        List<TicketCategory> ticketCategories = categoryCounts.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> new TicketCategory(entry.getKey(), entry.getValue()))
                .toList();

        long grossSales = 0;
        long cancellationTotal = 0;
        long netSales = 0;
        long cashSales = 0;
        long cardSales = 0;
        long refundTotal = 0;
        long cashRefunds = 0;
        long cardRefunds = 0;
        List<TicketbootRefund> refunds = refundRepository.findByShift_Id(shift.getId());
        for (TicketbootRefund refund : refunds) {
            refundTotal = Math.addExact(refundTotal, refund.getAmount());
            cashRefunds = Math.addExact(cashRefunds, refund.getCashAmount());
            cardRefunds = Math.addExact(cardRefunds, refund.getCardAmount());
        }
        long salesCount = 0;
        long cancellationCount = 0;
        long ticketCount = 0;
        for (TicketbootSale sale : shiftSales) {
            grossSales = Math.addExact(grossSales, sale.getTotal());
            if ("CANCELLED".equals(sale.getStatus())) {
                cancellationTotal = Math.addExact(cancellationTotal, sale.getTotal());
                cancellationCount++;
            } else {
                netSales = Math.addExact(netSales, sale.getTotal());
                cardSales = Math.addExact(cardSales, sale.getCardAmount());
                salesCount++;
                ticketCount += ticketCounts.getOrDefault(sale.getId(), 0L);
            }
            if ("COMPLETED".equals(sale.getStatus()) || refundedSaleIds.contains(sale.getId())) {
                cashSales = Math.addExact(cashSales, sale.getCashAmount());
            }
        }
        long expectedCash = Math.subtractExact(
                Math.addExact(shift.getOpeningAmount(), cashSales), cashRefunds);
        Long cashDifference = shift.getClosingAmount() == null
                ? null
                : Math.subtractExact(shift.getClosingAmount(), expectedCash);

        return new TicketbootShiftSummaryResponse(
                shift.getId(),
                cashierName(shift.getCashier()),
                shift.getOpenedAt(),
                shift.getClosedAt(),
                shift.getOpeningAmount(),
                expectedCash,
                shift.getClosingAmount(),
                cashDifference,
                grossSales,
                cancellationTotal,
                refundTotal,
                cashRefunds,
                cardRefunds,
                refunds.size(),
                netSales,
                cashSales,
                cardSales,
                salesCount,
                cancellationCount,
                ticketCount,
                shift.getNotes(),
                shift.getClosingNotes(),
                sales,
                ticketCategories
        );
    }

    private ShiftTotals getShiftTotals(UUID shiftId) {
        List<TicketbootSale> shiftSales = saleRepository.findByShift_IdOrderByCreatedAtAscFolioAsc(shiftId);
        Set<UUID> refundedSaleIds = getRefundedSaleIds(shiftSales);
        List<TicketbootSale> completedSales = saleRepository.findByShift_IdAndStatus(shiftId, "COMPLETED");
        long salesTotal = 0;
        long cashSales = 0;
        long cardPayments = 0;
        long cardPaymentCount = 0;
        for (TicketbootSale sale : completedSales) {
            salesTotal = Math.addExact(salesTotal, sale.getTotal());
            cardPayments = Math.addExact(cardPayments, sale.getCardAmount());
            if (sale.getCardAmount() > 0) {
                cardPaymentCount++;
            }
        }
        for (TicketbootSale sale : shiftSales) {
            if ("COMPLETED".equals(sale.getStatus()) || refundedSaleIds.contains(sale.getId())) {
                cashSales = Math.addExact(cashSales, sale.getCashAmount());
            }
        }
        long ticketCount = saleItemRepository.findBySale_Shift_Id(shiftId).stream()
                .filter(item -> "COMPLETED".equals(item.getSale().getStatus()))
                .mapToLong(TicketbootSaleItem::getQuantity)
                .sum();
        long cashRefunds = refundRepository.findByShift_Id(shiftId).stream()
                .map(TicketbootRefund::getCashAmount)
                .mapToLong(Integer::longValue)
                .sum();
        return new ShiftTotals(salesTotal, completedSales.size(), ticketCount,
                cashSales, cardPayments, cardPaymentCount, cashRefunds);
    }

    private Set<UUID> getRefundedSaleIds(List<TicketbootSale> sales) {
        if (sales.isEmpty()) {
            return Set.of();
        }
        List<UUID> saleIds = sales.stream().map(TicketbootSale::getId).toList();
        Set<UUID> refundedSaleIds = new HashSet<>();
        for (TicketbootRefund refund : refundRepository.findBySale_IdIn(saleIds)) {
            refundedSaleIds.add(refund.getSale().getId());
        }
        return refundedSaleIds;
    }

    private ActiveShift toActiveShift(TicketbootShift shift) {
        return new ActiveShift(
                shift.getId(),
                shift.getStatus(),
                cashierName(shift.getCashier()),
                shift.getOpenedAt(),
                shift.getOpeningAmount()
        );
    }

    private String cashierName(User cashier) {
        if (cashier == null || cashier.getFirstName() == null) {
            return null;
        }
        String lastName = cashier.getLastName();
        return lastName == null || lastName.isBlank()
                ? cashier.getFirstName()
                : cashier.getFirstName() + " " + lastName;
    }

    private Sale toSale(
            TicketbootSale sale,
            long ticketCount,
            com.zigzag.sizz.ticketboot.dto.TicketbootRefundResponse refund) {
        return new Sale(
                sale.getFolio(),
                sale.getCreatedAt(),
                sale.getTotal(),
                ticketCount,
                sale.getPaymentMethod(),
                sale.getStatus(),
                sale.getCashAmount(),
                sale.getCardAmount(),
                refund
        );
    }

    private com.zigzag.sizz.ticketboot.dto.TicketbootRefundResponse toRefundResponse(
            TicketbootRefund refund) {
        return new com.zigzag.sizz.ticketboot.dto.TicketbootRefundResponse(
                refund.getId(),
                refund.getAmount(),
                refund.getCashAmount(),
                refund.getCardAmount(),
                refund.getPaymentMethod(),
                refund.getCreatedAt(),
                refund.getRefundedBy() == null ? null : refund.getRefundedBy().getId(),
                refund.getReason(),
                refund.getStatus()
        );
    }

    private record ShiftTotals(
            long salesTotal,
            long salesCount,
            long ticketCount,
            long cashSales,
            long cardPayments,
            long cardPaymentCount,
            long cashRefunds
    ) {
        private static ShiftTotals empty() {
            return new ShiftTotals(0, 0, 0, 0, 0, 0, 0);
        }
    }
}
