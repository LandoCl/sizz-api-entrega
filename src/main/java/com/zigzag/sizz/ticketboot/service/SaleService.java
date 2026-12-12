package com.zigzag.sizz.ticketboot.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.zigzag.sizz.admin.service.MuseumCapacity;
import com.zigzag.sizz.catalog.model.Tariff;
import com.zigzag.sizz.catalog.repository.TariffRepository;
import com.zigzag.sizz.ticketboot.dto.CancelSaleRequest;
import com.zigzag.sizz.ticketboot.dto.SaleItemRequest;
import com.zigzag.sizz.ticketboot.dto.SaleRequest;
import com.zigzag.sizz.ticketboot.dto.SaleResponse;
import com.zigzag.sizz.ticketboot.model.Sale;
import com.zigzag.sizz.ticketboot.model.SaleItem;
import com.zigzag.sizz.ticketboot.model.Shift;
import com.zigzag.sizz.ticketboot.repository.SaleItemRepository;
import com.zigzag.sizz.ticketboot.repository.GuideTicketAccessRepository;
import com.zigzag.sizz.ticketboot.repository.SaleRepository;
import com.zigzag.sizz.ticketboot.repository.ShiftRepository;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;

@Service
public class SaleService {

    private static final ZoneId ZONE = ZoneId.of("America/Mexico_City");
    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final SaleRepository saleRepository;
    private final SaleItemRepository saleItemRepository;
    private final ShiftRepository shiftRepository;
    private final TariffRepository tariffRepository;
    private final UserRepository userRepository;
    private final GuideTicketAccessRepository guideTicketAccessRepository;
    private final MuseumCapacity museumCapacity;
    static final int MAX_TOTAL = 99_999_999;

    public SaleService(SaleRepository saleRepository,
                       SaleItemRepository saleItemRepository,
                       ShiftRepository shiftRepository,
                       TariffRepository tariffRepository,
                       UserRepository userRepository,
                       GuideTicketAccessRepository guideTicketAccessRepository,
                       MuseumCapacity museumCapacity) {
        this.saleRepository = saleRepository;
        this.saleItemRepository = saleItemRepository;
        this.shiftRepository = shiftRepository;
        this.tariffRepository = tariffRepository;
        this.userRepository = userRepository;
        this.guideTicketAccessRepository = guideTicketAccessRepository;
        this.museumCapacity = museumCapacity;
    }

    @Transactional
    public SaleResponse createSale(SaleRequest request, UUID actorId, boolean admin) {
         // El cajero de la venta es quien está autenticado; solo un ADMIN puede vender a nombre de otro usuario.
        if (!admin && !actorId.equals(request.cashierId())) {
            throw new AccessDeniedException("Cannot register a sale for another user");
        }

        User cashier = userRepository.findById(request.cashierId())
                .orElseThrow(() -> new IllegalArgumentException("Cashier not found"));
                 Shift shift = shiftRepository.findByUserAndStatusForUpdate(cashier, "OPEN")
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Cashier has no open shift"));

        LocalDate visitDate = request.visitDate() != null ? request.visitDate() : LocalDate.now(ZONE);

        // 1) Calcular los items con el precio de la BD (nunca el del frontend)
        record Line(Tariff tariff, int quantity, int unitPrice, int subtotal) {}
        List<Line> lines = new ArrayList<>();
        int total = 0;

        Map<UUID, Long> quantities = new HashMap<>();
        for (SaleItemRequest item : request.items()) {
            quantities.merge(item.tariffId(), (long) item.quantity(), Long::sum);
        }
        Map<UUID, Tariff> tariffs = SaleTariffAvailability.validate(
                tariffRepository, quantities, visitDate, HttpStatus.CONFLICT, true, museumCapacity);
        for (SaleItemRequest item : request.items()) {
            Tariff tariff = tariffs.get(item.tariffId());
            int unitPrice = tariff.getPrice();
            if (unitPrice < 0 || item.quantity() <= 0
                    || (unitPrice > 0 && item.quantity() > MAX_TOTAL / unitPrice)) {
                throw new IllegalArgumentException("Sale item exceeds the maximum allowed amount");
            }
            int subtotal = unitPrice * item.quantity();
            if (subtotal > MAX_TOTAL - total) {
                throw new IllegalArgumentException("Sale total exceeds the maximum allowed amount");
            }
            lines.add(new Line(tariff, item.quantity(), unitPrice, subtotal));
            total += subtotal;
        }

        // 2) Validar el pago
        int cash = request.cashAmount() != null ? request.cashAmount() : 0;
        int card = request.cardAmount() != null ? request.cardAmount() : 0;
        validatePayment(request.paymentMethod(), cash, card, total);

        // 3) Guardar la venta y sus items
        Sale sale = new Sale(generateFolio(), shift, cashier, request.visitorName(),
        request.visitorEmail(), visitDate, request.paymentMethod(),
        cash, card, total, Instant.now());
        saleRepository.save(sale);

        List<SaleItem> items = lines.stream()
        .map(l -> new SaleItem(sale, l.tariff(), l.tariff().getVisitorType(),
        l.quantity(), l.unitPrice(), l.subtotal()))
                .toList();
        saleItemRepository.saveAll(items);

        return SaleResponse.fromEntity(sale, items);
    }

       @Transactional
    public SaleResponse cancelSale(String folio, CancelSaleRequest request, UUID actorId, boolean admin) {
        //Bloquear el turno ANTES de leer la venta, para ver su estado ya confirmado
        UUID shiftId = saleRepository.findShiftIdByFolio(folio)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sale not found"));
        Shift shift = shiftRepository.findByIdForUpdate(shiftId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Shift not found"));

        // Solo un admin cancela ventas de esa caja.
        if (!admin && !actorId.equals(shift.getUser().getId())) {
            throw new AccessDeniedException("Cannot cancel a sale from another user's shift");
        }

        Sale sale = saleRepository.findByFolioForUpdate(folio)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sale not found"));

        if (!"COMPLETED".equals(sale.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sale is already cancelled");
        }
        if (!guideTicketAccessRepository.findEnteredFolios(List.of(sale.getFolio())).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El boleto ya registró su ingreso y no puede cancelarse.");
        }
        if (!"OPEN".equals(shift.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot cancel a sale from a closed shift");
        }

        // el esponsable de la cancelación es el usuario autenticado; cancelledById del cuerpo
        //    se conserva en el contrato pero no se utiliza para atribuir la acción.
        User by = userRepository.findById(actorId)
                .orElseThrow(() -> new IllegalArgumentException("User not found"));

        sale.cancel(request.reason(), by, Instant.now());
        return SaleResponse.fromEntity(sale, saleItemRepository.findBySale(sale));
    }

    @Transactional(readOnly = true)
    public SaleResponse getByFolio(String folio) {
        Sale sale = saleRepository.findByFolio(folio)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sale not found"));
        return SaleResponse.fromEntity(sale, saleItemRepository.findBySale(sale));
    }

    // Comparte el bloqueo de la fila de venta con las operaciones de cancelación.
    SaleResponse getByFolioForUpdate(String folio) {
        Sale sale = saleRepository.findByFolioForUpdate(folio)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sale not found"));
        return SaleResponse.fromEntity(sale, saleItemRepository.findBySale(sale));
    }

    @Transactional(readOnly = true)
    public Page<SaleResponse> search(LocalDate date, String status, Pageable pageable) {
        return saleRepository.search(date, status, pageable)
                .map(s -> SaleResponse.fromEntity(s, saleItemRepository.findBySale(s)));
    }

    private void validatePayment(String method, int cash, int card, int total) {
        switch (method) {
            case "CASH" -> {
                if (cash != total || card != 0)
                    throw new IllegalArgumentException("Cash amount must equal the total");
            }
            case "CARD" -> {
                if (card != total || cash != 0)
                    throw new IllegalArgumentException("Card amount must equal the total");
            }
            case "MIXED" -> {
                if (cash <= 0 || card <= 0 || cash + card != total)
                    throw new IllegalArgumentException("Cash + card must equal the total");
            }
            default -> throw new IllegalArgumentException("Invalid payment method");
        }
    }

    private String generateFolio() {
        String folio;
        do {
            String random = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
            folio = "ZZ-" + LocalDate.now(ZONE).format(DATE_FMT) + "-" + random;
        } while (saleRepository.existsByFolio(folio));
        return folio;
    }
}
