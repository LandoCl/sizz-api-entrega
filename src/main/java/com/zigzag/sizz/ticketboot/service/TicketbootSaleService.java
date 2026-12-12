package com.zigzag.sizz.ticketboot.service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.zigzag.sizz.admin.service.MuseumCapacity;
import com.zigzag.sizz.catalog.model.Tariff;
import com.zigzag.sizz.catalog.repository.TariffRepository;
import com.zigzag.sizz.ticketboot.dto.TicketbootRefundResponse;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleCancelRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleCancellationRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleHistoryResponse;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleRequest.SaleItem;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleResponse;
import com.zigzag.sizz.ticketboot.model.TicketbootRefund;
import com.zigzag.sizz.ticketboot.model.TicketbootSale;
import com.zigzag.sizz.ticketboot.model.TicketbootSaleItem;
import com.zigzag.sizz.ticketboot.model.TicketbootShift;
import com.zigzag.sizz.ticketboot.repository.TicketbootRefundRepository;
import com.zigzag.sizz.ticketboot.repository.GuideTicketAccessRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootSaleItemRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootSaleRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootShiftRepository;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;

@Service
public class TicketbootSaleService {

    private static final DateTimeFormatter FOLIO_DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final String CHECKOUT_CANCELLATION_REASON =
            "Cancelada desde checkout antes de completar el cobro.";

    private final TicketbootShiftRepository shiftRepository;
    private final TicketbootSaleRepository saleRepository;
    private final TicketbootSaleItemRepository saleItemRepository;
    private final TicketbootRefundRepository refundRepository;
    private final TariffRepository tariffRepository;
    private final UserRepository userRepository;
    private final GuideTicketAccessRepository guideTicketAccessRepository;
    private final MuseumCapacity museumCapacity;

    public TicketbootSaleService(
            TicketbootShiftRepository shiftRepository,
            TicketbootSaleRepository saleRepository,
            TicketbootSaleItemRepository saleItemRepository,
            TicketbootRefundRepository refundRepository,
            TariffRepository tariffRepository,
            UserRepository userRepository,
            GuideTicketAccessRepository guideTicketAccessRepository,
            MuseumCapacity museumCapacity) {
        this.shiftRepository = shiftRepository;
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.refundRepository = refundRepository;
        this.tariffRepository = tariffRepository;
        this.userRepository = userRepository;
        this.guideTicketAccessRepository = guideTicketAccessRepository;
        this.museumCapacity = museumCapacity;
    }

    @Transactional(readOnly = true)
    public List<TicketbootSaleHistoryResponse> getSales(UUID cashierId, boolean administrator) {
        List<TicketbootSale> sales = administrator
                ? saleRepository.findAllByOrderByCreatedAtDesc()
                : saleRepository.findByCashier_IdOrderByCreatedAtDesc(cashierId);
        Map<UUID, Long> ticketCounts = getTicketCounts(sales);
        Map<UUID, TicketbootRefundResponse> refunds = getRefunds(sales);
        Set<String> enteredFolios = guideTicketAccessRepository.findEnteredFolios(
                sales.stream().map(TicketbootSale::getFolio).toList());
        return sales.stream()
                .map(sale -> toHistoryResponse(sale,
                        ticketCounts.getOrDefault(sale.getId(), 0L), refunds.get(sale.getId()),
                        enteredFolios.contains(sale.getFolio())))
                .toList();
    }

    @Transactional
    public TicketbootSaleResponse createSale(UUID cashierId, TicketbootSaleRequest request) {
        TicketbootShift shift = requireOpenShift(cashierId);
        List<PricedItem> items = calculateSale(request.visitDate(), request.items(), true);
        int total = calculateTotal(items);
        validatePayment(request.paymentMethod(), request.cashAmount(), request.cardAmount(), total);

        TicketbootSale sale = saleRepository.save(new TicketbootSale(
                createFolio(),
                shift,
                shift.getCashier(),
                request.visitDate(),
                request.paymentMethod(),
                request.cashAmount(),
                request.cardAmount(),
                total,
                "COMPLETED"
        ));
        saveSaleItems(sale, items);
        return toSaleResponse(sale, ticketCount(items), null);
    }

    @Transactional
    public TicketbootSaleResponse createCancellation(
            UUID cashierId,
            TicketbootSaleCancellationRequest request) {
        TicketbootShift shift = requireOpenShift(cashierId);
        List<PricedItem> items = calculateSale(request.visitDate(), request.items(), false);
        int total = calculateTotal(items);
        User cashier = shift.getCashier();
        TicketbootSale sale = saleRepository.save(new TicketbootSale(
                createFolio(),
                shift,
                cashier,
                request.visitDate(),
                "CASH",
                0,
                0,
                total,
                "CANCELLED"
        ));
        sale.cancel(cashier, CHECKOUT_CANCELLATION_REASON);
        saveSaleItems(sale, items);
        return toSaleResponse(sale, ticketCount(items), null);
    }

    @Transactional
    public TicketbootSaleResponse cancelSale(
            UUID cashierId,
            String folio,
            TicketbootSaleCancelRequest request,
            boolean administrator) {
        TicketbootShift shift = requireOpenShift(cashierId);
        TicketbootSale sale = (administrator
                ? saleRepository.findFirstByFolio(folio)
                : saleRepository.findFirstByFolioAndCashier_Id(folio, cashierId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "No se encontró la venta."));
        if (!"COMPLETED".equals(sale.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "La venta ya fue cancelada anteriormente.");
        }
        if (refundRepository.existsBySale_Id(sale.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "La venta ya tiene una devolución registrada.");
        }
        if (!guideTicketAccessRepository.findEnteredFolios(List.of(sale.getFolio())).isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "El boleto ya registró su ingreso y no puede cancelarse.");
        }

        User cashier = userRepository.findById(cashierId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "La sesión del cajero ya no es válida."));
        int refundAmount = Math.addExact(sale.getCashAmount(), sale.getCardAmount());
        if (refundAmount != sale.getTotal()) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Los importes pagados no coinciden con el total de la venta.");
        }

        String refundStatus = sale.getCardAmount() > 0 ? "PENDING_CARD" : "COMPLETED";
        TicketbootRefund refund = refundAmount == 0
                ? null
                : refundRepository.save(new TicketbootRefund(
                        sale,
                        shift,
                        refundAmount,
                        sale.getCashAmount(),
                        sale.getCardAmount(),
                        sale.getPaymentMethod(),
                        cashier,
                        request.reason().trim(),
                        refundStatus
                ));
        sale.cancel(cashier, request.reason().trim());
        saleRepository.save(sale);
        long ticketCount = saleItemRepository.findBySale_Id(sale.getId()).stream()
                .mapToLong(TicketbootSaleItem::getQuantity)
                .sum();
        return toSaleResponse(sale, ticketCount, refund == null ? null : toRefundResponse(refund));
    }

    TicketbootShift requireOpenShift(UUID cashierId) {
        return shiftRepository
                .findFirstByCashier_IdAndStatusAndIdIsNotNullOrderByOpenedAtDesc(cashierId, "OPEN")
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.CONFLICT, "Abre un turno antes de registrar ventas o devoluciones."));
    }

    private List<PricedItem> calculateSale(LocalDate visitDate, List<SaleItem> items, boolean completingSale) {
        Map<UUID, Long> quantities = new HashMap<>();
        for (SaleItem item : items) {
            quantities.merge(item.tariffId(), (long) item.quantity(), Long::sum);
        }
        Map<UUID, Tariff> tariffs = SaleTariffAvailability.validate(
                tariffRepository, quantities, visitDate, HttpStatus.BAD_REQUEST, completingSale, museumCapacity);
        return items.stream()
                .map(item -> new PricedItem(tariffs.get(item.tariffId()), item.quantity()))
                .toList();
    }

    private int calculateTotal(List<PricedItem> items) {
        int total = 0;
        for (PricedItem item : items) {
            int unitPrice = item.tariff().getPrice();
            int quantity = item.quantity();
            if (unitPrice < 0 || quantity <= 0
                    || (unitPrice > 0 && quantity > SaleService.MAX_TOTAL / unitPrice)) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "El total de la venta excede el máximo permitido.");
            }
            int subtotal = unitPrice * quantity;
            if (subtotal > SaleService.MAX_TOTAL - total) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "El total de la venta excede el máximo permitido.");
            }
            total += subtotal;
        }
        return total;
    }

    void validatePayment(String paymentMethod, int cashAmount, int cardAmount, int total) {
        if (cashAmount + cardAmount != total) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Los importes de pago deben coincidir con el total.");
        }
        boolean valid = switch (paymentMethod) {
            case "CASH" -> cashAmount == total && cardAmount == 0;
            case "CARD" -> cardAmount == total && cashAmount == 0;
            case "MIXED" -> cashAmount > 0 && cardAmount > 0;
            default -> false;
        };
        if (!valid) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "La forma de pago no coincide con los importes.");
        }
    }

    String createFolio() {
        return "TQ-" + LocalDate.now().format(FOLIO_DATE) + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private void saveSaleItems(TicketbootSale sale, List<PricedItem> items) {
        List<TicketbootSaleItem> saleItems = items.stream()
                .map(item -> new TicketbootSaleItem(
                        sale,
                        item.tariff().getId(),
                        item.tariff().getVisitorType(),
                        item.quantity(),
                        item.tariff().getPrice()))
                .toList();
        saleItemRepository.saveAll(saleItems);
    }

    private long ticketCount(List<PricedItem> items) {
        return items.stream().mapToLong(PricedItem::quantity).sum();
    }

    private Map<UUID, Long> getTicketCounts(List<TicketbootSale> sales) {
        if (sales.isEmpty()) {
            return Map.of();
        }
        List<UUID> saleIds = sales.stream().map(TicketbootSale::getId).toList();
        Map<UUID, Long> ticketCounts = new HashMap<>();
        for (TicketbootSaleItem item : saleItemRepository.findBySale_IdIn(saleIds)) {
            ticketCounts.merge(item.getSale().getId(), (long) item.getQuantity(), Math::addExact);
        }
        return ticketCounts;
    }

    private Map<UUID, TicketbootRefundResponse> getRefunds(List<TicketbootSale> sales) {
        if (sales.isEmpty()) {
            return Map.of();
        }
        List<UUID> saleIds = sales.stream().map(TicketbootSale::getId).toList();
        Map<UUID, TicketbootRefundResponse> refunds = new HashMap<>();
        for (TicketbootRefund refund : refundRepository.findBySale_IdIn(saleIds)) {
            refunds.put(refund.getSale().getId(), toRefundResponse(refund));
        }
        return refunds;
    }

    TicketbootSaleResponse toSaleResponse(
            TicketbootSale sale,
            long ticketCount,
            TicketbootRefundResponse refund) {
        return new TicketbootSaleResponse(
                sale.getFolio(),
                sale.getCreatedAt(),
                sale.getVisitDate(),
                sale.getTotal(),
                sale.getCashAmount(),
                sale.getCardAmount(),
                ticketCount,
                paymentMethod(sale),
                sale.getStatus(),
                refund
        );
    }

    private TicketbootSaleHistoryResponse toHistoryResponse(
            TicketbootSale sale,
            long ticketCount,
            TicketbootRefundResponse refund,
            boolean entryRegistered) {
        return new TicketbootSaleHistoryResponse(
                sale.getFolio(),
                sale.getCreatedAt(),
                sale.getVisitDate(),
                sale.getTotal(),
                sale.getCashAmount(),
                sale.getCardAmount(),
                ticketCount,
                paymentMethod(sale),
                sale.getStatus(),
                refund,
                entryRegistered
        );
    }

    private TicketbootRefundResponse toRefundResponse(TicketbootRefund refund) {
        return new TicketbootRefundResponse(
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

    private String paymentMethod(TicketbootSale sale) {
        return sale.getCashAmount() == 0 && sale.getCardAmount() == 0
                ? "NONE"
                : sale.getPaymentMethod();
    }

    private record PricedItem(Tariff tariff, Integer quantity) {
    }
}
