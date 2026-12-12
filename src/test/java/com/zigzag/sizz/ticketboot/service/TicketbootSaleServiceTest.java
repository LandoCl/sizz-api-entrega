package com.zigzag.sizz.ticketboot.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.zigzag.sizz.admin.service.MuseumCapacity;
import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.catalog.model.Tariff;
import com.zigzag.sizz.catalog.model.VisitorType;
import com.zigzag.sizz.catalog.repository.TariffRepository;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleCancelRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleCancellationRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleRequest;
import com.zigzag.sizz.ticketboot.model.TicketbootRefund;
import com.zigzag.sizz.ticketboot.model.TicketbootSale;
import com.zigzag.sizz.ticketboot.model.TicketbootSaleItem;
import com.zigzag.sizz.ticketboot.model.TicketbootShift;
import com.zigzag.sizz.ticketboot.repository.TicketbootRefundRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootSaleItemRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootSaleRepository;
import com.zigzag.sizz.ticketboot.repository.GuideTicketAccessRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootShiftRepository;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;

class TicketbootSaleServiceTest {

    @Test
    void cancellationRegistersCashRefundAndMarksSaleCancelled() {
        TestContext context = new TestContext("CASH", 10000, 0);

        var response = context.service.cancelSale(
                context.cashierId, context.sale.getFolio(),
                new TicketbootSaleCancelRequest("Cliente desistió"), false);

        assertEquals("CANCELLED", response.status());
        assertEquals(10000, response.refund().amount());
        assertEquals(10000, response.refund().cashAmount());
        assertEquals(0, response.refund().cardAmount());
        assertEquals("COMPLETED", response.refund().status());
        verify(context.sale).cancel(context.cashier, "Cliente desistió");
    }

    @Test
    void cancellationSeparatesMixedRefundAndLeavesCardRefundPending() {
        TestContext context = new TestContext("MIXED", 4000, 6000);

        var response = context.service.cancelSale(
                context.cashierId, context.sale.getFolio(),
                new TicketbootSaleCancelRequest("Devolución mixta"), false);

        assertEquals(10000, response.refund().amount());
        assertEquals(4000, response.refund().cashAmount());
        assertEquals(6000, response.refund().cardAmount());
        assertEquals("PENDING_CARD", response.refund().status());
    }

    @Test
    void cancellationRejectsAlreadyCancelledSaleWithoutRegisteringDuplicateRefund() {
        TestContext context = new TestContext("CASH", 10000, 0);
        when(context.refundRepository.existsBySale_Id(context.saleId)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> context.service.cancelSale(
                        context.cashierId, context.sale.getFolio(),
                        new TicketbootSaleCancelRequest("Duplicada"), false));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(context.refundRepository, never()).save(any(TicketbootRefund.class));
        verify(context.sale, never()).cancel(any(), any());
    }

    @Test
    void cancellationRejectsSaleNotOwnedByCashierOrNotFound() {
        TestContext context = new TestContext("CASH", 10000, 0);
        when(context.saleRepository.findFirstByFolioAndCashier_Id(context.sale.getFolio(), context.cashierId))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> context.service.cancelSale(
                        context.cashierId, context.sale.getFolio(),
                        new TicketbootSaleCancelRequest("No existe"), false));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(context.refundRepository, never()).save(any(TicketbootRefund.class));
    }

    @Test
    void freeSaleCancellationDoesNotCreateZeroRefundAndLocksShiftBeforeSale() {
        TestContext context = new TestContext("CASH", 0, 0);

        var response = context.service.cancelSale(
                context.cashierId, context.sale.getFolio(),
                new TicketbootSaleCancelRequest("Cancelación gratuita"), false);

        assertEquals("CANCELLED", response.status());
        assertNull(response.refund());
        verify(context.refundRepository, never()).save(any(TicketbootRefund.class));
        InOrder lockOrder = inOrder(context.shiftRepository, context.saleRepository);
        lockOrder.verify(context.shiftRepository)
                .findFirstByCashier_IdAndStatusAndIdIsNotNullOrderByOpenedAtDesc(context.cashierId, "OPEN");
        lockOrder.verify(context.saleRepository)
                .findFirstByFolioAndCashier_Id(context.sale.getFolio(), context.cashierId);
    }

    @Test
    void administratorCanCancelAnotherCashiersSaleAndIsRecordedAsActor() {
        TestContext context = new TestContext("CASH", 10000, 0);
        UUID administratorId = UUID.randomUUID();
        User administrator = mock(User.class);
        when(administrator.getId()).thenReturn(administratorId);
        when(context.shiftRepository.findFirstByCashier_IdAndStatusAndIdIsNotNullOrderByOpenedAtDesc(
                administratorId, "OPEN")).thenReturn(Optional.of(mock(TicketbootShift.class)));
        when(context.saleRepository.findFirstByFolio(context.sale.getFolio()))
                .thenReturn(Optional.of(context.sale));
        when(context.userRepository.findById(administratorId)).thenReturn(Optional.of(administrator));

        var response = context.service.cancelSale(
                administratorId, context.sale.getFolio(),
                new TicketbootSaleCancelRequest("Cancelación administrativa"), true);

        assertEquals(administratorId, response.refund().refundedBy());
        verify(context.sale).cancel(administrator, "Cancelación administrativa");
        verify(context.saleRepository, never())
                .findFirstByFolioAndCashier_Id(context.sale.getFolio(), administratorId);
    }

    @Test
    void checkoutCancellationRejectsTotalAboveDatabaseMaximumBeforeSaving() {
        CheckoutContext context = new CheckoutContext(60_000_000);
        TicketbootSaleCancellationRequest request = new TicketbootSaleCancellationRequest(
                LocalDate.now(), List.of(new TicketbootSaleRequest.SaleItem(context.tariffId, 2)));

        ResponseStatusException exception = org.junit.jupiter.api.Assertions.assertThrows(
                ResponseStatusException.class,
                () -> context.service.createCancellation(context.cashierId, request));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(context.saleRepository, never()).save(any(TicketbootSale.class));
        verify(context.saleItemRepository, never()).saveAll(any());
    }

    @Test
    void checkoutAcceptsMaximumPersistibleTotal() {
        CheckoutContext context = new CheckoutContext(99_999_999);
        TicketbootSaleCancellationRequest request = new TicketbootSaleCancellationRequest(
                LocalDate.now(), List.of(new TicketbootSaleRequest.SaleItem(context.tariffId, 1)));

        var response = context.service.createCancellation(context.cashierId, request);

        assertEquals(99_999_999, response.total());
        verify(context.saleRepository).save(any(TicketbootSale.class));
        verify(context.saleItemRepository).saveAll(any());
    }

    @Test
    void mixedCheckoutRejectsTotalBeyondMaximumEvenWhenEachPaymentIsRepresentable() {
        CheckoutContext context = new CheckoutContext(100_000_000);
        var request = new TicketbootSaleRequest(
                LocalDate.now(),
                "MIXED",
                50_000_000,
                50_000_000,
                List.of(new TicketbootSaleRequest.SaleItem(context.tariffId, 1)));

        ResponseStatusException exception = org.junit.jupiter.api.Assertions.assertThrows(
                ResponseStatusException.class,
                () -> context.service.createSale(context.cashierId, request));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(context.saleRepository, never()).save(any(TicketbootSale.class));
    }

    @Test
    void checkoutCountsDuplicateLinesAgainstTheTariffLimits() {
        CheckoutContext context = new CheckoutContext(0);
        var request = new TicketbootSaleRequest(LocalDate.now(), "CASH", 0, 0, List.of(
                new TicketbootSaleRequest.SaleItem(context.tariffId, 2),
                new TicketbootSaleRequest.SaleItem(context.tariffId, 2)));
        when(context.tariff.getMaxPerSale()).thenReturn(3, 4);
        when(context.tariff.getTotalCapacity()).thenReturn(10);
        when(context.tariffRepository.countSoldTickets(context.tariffId)).thenReturn(7L);

        var saleLimit = org.junit.jupiter.api.Assertions.assertThrows(ResponseStatusException.class,
                () -> context.service.createSale(context.cashierId, request));
        assertEquals("Se excedió el máximo de boletos por venta.", saleLimit.getReason());
        var capacityLimit = org.junit.jupiter.api.Assertions.assertThrows(ResponseStatusException.class,
                () -> context.service.createSale(context.cashierId, request));
        assertEquals("La tarifa no tiene cupo suficiente.", capacityLimit.getReason());
        verify(context.saleRepository, never()).save(any(TicketbootSale.class));
    }

    @Test
    void checkoutAcceptsGeneralSeasonTariff() {
        CheckoutContext context = new CheckoutContext(100);
        when(context.museumCapacity.lockCurrent()).thenReturn(3);
        when(context.tariff.isSeasonSpecial()).thenReturn(true);
        when(context.tariff.getActivity()).thenReturn(null);
        when(context.tariff.getVisitorType()).thenReturn(null);
        var request = new TicketbootSaleRequest(LocalDate.now(), "CASH", 100, 0,
                List.of(new TicketbootSaleRequest.SaleItem(context.tariffId, 1)));

        var response = context.service.createSale(context.cashierId, request);

        assertEquals("COMPLETED", response.status());
        assertEquals(1, response.ticketCount());
        verify(context.saleItemRepository).saveAll(any());
    }

    @Test
    void checkoutWithNoMuseumCapacityRejectsPaymentAndAllowsRecordingACancellation() {
        CheckoutContext context = new CheckoutContext(100);
        when(context.tariff.getActivity()).thenReturn(null);
        when(context.museumCapacity.lockCurrent()).thenThrow(new ResponseStatusException(
                HttpStatus.CONFLICT, "Define el aforo máximo del museo en Configuración."));
        var items = List.of(new TicketbootSaleRequest.SaleItem(context.tariffId, 1));

        var error = assertThrows(ResponseStatusException.class, () -> context.service.createSale(
                context.cashierId, new TicketbootSaleRequest(LocalDate.now(), "CASH", 100, 0, items)));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(context.saleRepository, never()).save(any(TicketbootSale.class));

        var cancellation = context.service.createCancellation(context.cashierId,
                new TicketbootSaleCancellationRequest(LocalDate.now(), items));
        assertEquals("CANCELLED", cancellation.status());
    }

    @Test
    void checkoutAppliesMuseumLimitToTheWholeFolio() {
        CheckoutContext context = new CheckoutContext(100);
        when(context.tariff.getActivity()).thenReturn(null);
        when(context.museumCapacity.lockCurrent()).thenReturn(3);
        var otherTariff = new Tariff(null, null, 100, LocalDate.now().minusDays(1), null, true, java.time.Instant.now());
        when(context.tariffRepository.findByIdForUpdate(otherTariff.getId())).thenReturn(Optional.of(otherTariff));
        var today = LocalDate.now();

        var aboveLimit = new TicketbootSaleRequest(today, "CASH", 400, 0, List.of(
                new TicketbootSaleRequest.SaleItem(context.tariffId, 2),
                new TicketbootSaleRequest.SaleItem(otherTariff.getId(), 2)));
        var error = assertThrows(ResponseStatusException.class, () -> context.service.createSale(context.cashierId, aboveLimit));
        assertEquals(HttpStatus.CONFLICT, error.getStatusCode());
        verify(context.saleRepository, never()).save(any(TicketbootSale.class));

        var atLimit = new TicketbootSaleRequest(today, "CASH", 300, 0, List.of(
                new TicketbootSaleRequest.SaleItem(context.tariffId, 2),
                new TicketbootSaleRequest.SaleItem(otherTariff.getId(), 1)));
        assertEquals(3, context.service.createSale(context.cashierId, atLimit).ticketCount());
    }

    @Test
    void checkoutAllowsFreeSaleAndCancellation() {
        CheckoutContext context = new CheckoutContext(0);
        LocalDate visitDate = LocalDate.now();
        List<TicketbootSaleRequest.SaleItem> items =
                List.of(new TicketbootSaleRequest.SaleItem(context.tariffId, 1));

        var saleResponse = context.service.createSale(context.cashierId,
                new TicketbootSaleRequest(visitDate, "CASH", 0, 0, items));
        var cancellationResponse = context.service.createCancellation(context.cashierId,
                new TicketbootSaleCancellationRequest(visitDate, items));

        assertEquals("COMPLETED", saleResponse.status());
        assertEquals(0, saleResponse.total());
        assertEquals(1, saleResponse.ticketCount());
        assertEquals("CANCELLED", cancellationResponse.status());
        assertEquals(0, cancellationResponse.total());
        verify(context.saleRepository, org.mockito.Mockito.times(2)).save(any(TicketbootSale.class));
        verify(context.saleItemRepository, org.mockito.Mockito.times(2)).saveAll(any());
    }

    @Test
    void rejectsCancellationAfterEntryWithoutCreatingARefund() {
        TestContext context = new TestContext("CASH", 100, 0);
        String folio = context.sale.getFolio();
        when(context.guideTicketAccessRepository.findEnteredFolios(List.of(folio)))
                .thenReturn(java.util.Set.of(folio));

        var exception = assertThrows(ResponseStatusException.class,
                () -> context.service.cancelSale(context.cashierId, folio,
                        new TicketbootSaleCancelRequest("Solicitud de devolución"), false));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(context.refundRepository, org.mockito.Mockito.never()).save(any());
        verify(context.saleRepository, org.mockito.Mockito.never()).save(any());
    }

    private static final class TestContext {
        private final UUID cashierId = UUID.randomUUID();
        private final UUID saleId = UUID.randomUUID();
        private final User cashier = mock(User.class);
        private final TicketbootSale sale = mock(TicketbootSale.class);
        private final TicketbootRefundRepository refundRepository = mock(TicketbootRefundRepository.class);
        private final TicketbootSaleRepository saleRepository = mock(TicketbootSaleRepository.class);
        private final TicketbootShiftRepository shiftRepository = mock(TicketbootShiftRepository.class);
        private final UserRepository userRepository = mock(UserRepository.class);
        private final GuideTicketAccessRepository guideTicketAccessRepository = mock(GuideTicketAccessRepository.class);
        private final TicketbootSaleService service;

        private TestContext(String paymentMethod, int cash, int card) {
            TicketbootShift shift = mock(TicketbootShift.class);
            TicketbootSaleItem item = mock(TicketbootSaleItem.class);
            TicketbootSaleItemRepository saleItemRepository = mock(TicketbootSaleItemRepository.class);

            when(cashier.getId()).thenReturn(cashierId);
            when(shift.getCashier()).thenReturn(cashier);
            when(sale.getId()).thenReturn(saleId);
            when(sale.getFolio()).thenReturn("TQ-TEST-0001");
            when(sale.getTotal()).thenReturn(cash + card);
            when(sale.getCashAmount()).thenReturn(cash);
            when(sale.getCardAmount()).thenReturn(card);
            when(sale.getPaymentMethod()).thenReturn(paymentMethod);
            when(sale.getStatus()).thenReturn("COMPLETED", "CANCELLED");
            when(item.getQuantity()).thenReturn(2);
            when(shiftRepository.findFirstByCashier_IdAndStatusAndIdIsNotNullOrderByOpenedAtDesc(
                    cashierId, "OPEN")).thenReturn(Optional.of(shift));
            when(saleRepository.findFirstByFolioAndCashier_Id(sale.getFolio(), cashierId))
                    .thenReturn(Optional.of(sale));
            when(saleItemRepository.findBySale_Id(saleId)).thenReturn(List.of(item));
            when(userRepository.findById(cashierId)).thenReturn(Optional.of(cashier));
            when(refundRepository.save(any(TicketbootRefund.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));

            service = new TicketbootSaleService(
                    shiftRepository,
                    saleRepository,
                    saleItemRepository,
                    refundRepository,
                    mock(TariffRepository.class),
                    userRepository,
                    guideTicketAccessRepository,
                    mock(MuseumCapacity.class));
        }
    }

    private static final class CheckoutContext {
        private final UUID cashierId = UUID.randomUUID();
        private final UUID tariffId = UUID.randomUUID();
        private final User cashier = mock(User.class);
        private final TicketbootShift shift = mock(TicketbootShift.class);
        private final TicketbootSaleRepository saleRepository = mock(TicketbootSaleRepository.class);
        private final TicketbootSaleItemRepository saleItemRepository = mock(TicketbootSaleItemRepository.class);
        private final TicketbootSaleService service;
        private final MuseumCapacity museumCapacity = mock(MuseumCapacity.class);
        private final TariffRepository tariffRepository = mock(TariffRepository.class);
        private final Tariff tariff = mock(Tariff.class);

        private CheckoutContext(int tariffPrice) {
            TicketbootShiftRepository shiftRepository = mock(TicketbootShiftRepository.class);
            TicketbootRefundRepository refundRepository = mock(TicketbootRefundRepository.class);
            UserRepository userRepository = mock(UserRepository.class);
            Activity activity = mock(Activity.class);
            VisitorType visitorType = mock(VisitorType.class);

            when(cashier.getId()).thenReturn(cashierId);
            when(shift.getCashier()).thenReturn(cashier);
            when(tariff.getId()).thenReturn(tariffId);
            when(tariff.getPrice()).thenReturn(tariffPrice);
            when(tariff.getMaxPerSale()).thenReturn(null);
            when(tariff.getTotalCapacity()).thenReturn(null);
            when(tariff.isActive()).thenReturn(true);
            when(tariff.isOnSale(any(LocalDate.class))).thenReturn(true);
            when(tariff.getActivity()).thenReturn(activity);
            when(activity.isActive()).thenReturn(true);
            when(tariff.getVisitorType()).thenReturn(visitorType);
            when(visitorType.isActive()).thenReturn(true);
            when(tariff.getValidFrom()).thenReturn(LocalDate.now().minusDays(1));
            when(tariff.getValidUntil()).thenReturn(null);
            when(shiftRepository.findFirstByCashier_IdAndStatusAndIdIsNotNullOrderByOpenedAtDesc(
                    cashierId, "OPEN")).thenReturn(Optional.of(shift));
            when(tariffRepository.findByIdForUpdate(tariffId)).thenReturn(Optional.of(tariff));
            when(saleRepository.save(any(TicketbootSale.class)))
                    .thenAnswer(invocation -> invocation.getArgument(0));
            when(saleItemRepository.saveAll(any())).thenAnswer(invocation -> invocation.getArgument(0));

            service = new TicketbootSaleService(
                    shiftRepository,
                    saleRepository,
                    saleItemRepository,
                    refundRepository,
                    tariffRepository,
                    userRepository,
                    mock(GuideTicketAccessRepository.class),
                    museumCapacity);
        }
    }
}
