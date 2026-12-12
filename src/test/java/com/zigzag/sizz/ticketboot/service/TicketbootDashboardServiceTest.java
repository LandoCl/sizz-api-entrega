package com.zigzag.sizz.ticketboot.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.zigzag.sizz.ticketboot.model.TicketbootRefund;
import com.zigzag.sizz.ticketboot.model.TicketbootSale;
import com.zigzag.sizz.ticketboot.model.TicketbootShift;
import com.zigzag.sizz.ticketboot.repository.TicketbootRefundRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootSaleItemRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootSaleRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootShiftRepository;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;

class TicketbootDashboardServiceTest {

    @Test
    void sameShiftRefundRestoresExpectedCashInSummaryAndDashboard() {
        Fixture fixture = new Fixture(true);

        var summary = fixture.service.getShiftSummary(fixture.cashierId, fixture.shiftId);
        var dashboard = fixture.service.getDashboard(fixture.cashierId, java.time.LocalDate.now());

        assertEquals(10000, summary.expectedCash());
        assertEquals(10000, dashboard.cashInDrawer());
        assertEquals(4000, summary.cashSales());
        assertEquals(4000, summary.cashRefunds());
        assertEquals(0, summary.cashDifference());
    }

    @Test
    void laterRefundDoesNotRewriteOriginalShiftAndIsDeductedFromRefundShift() {
        Fixture fixture = new Fixture(false);

        var originalShiftDashboard = fixture.service.getDashboard(
                fixture.cashierId, java.time.LocalDate.now());
        var refundShiftDashboard = fixture.service.getDashboard(
                fixture.refundCashierId, java.time.LocalDate.now());

        assertEquals(14000, originalShiftDashboard.cashInDrawer());
        assertEquals(6000, refundShiftDashboard.cashInDrawer());
    }

    private static final class Fixture {
        private final UUID cashierId = UUID.randomUUID();
        private final UUID refundCashierId = UUID.randomUUID();
        private final UUID shiftId = UUID.randomUUID();
        private final UUID refundShiftId = UUID.randomUUID();
        private final TicketbootShift saleShift = mock(TicketbootShift.class);
        private final TicketbootShift refundShift = mock(TicketbootShift.class);
        private final TicketbootSale sale = mock(TicketbootSale.class);
        private final TicketbootRefund refund = mock(TicketbootRefund.class);
        private final TicketbootShiftRepository shiftRepository = mock(TicketbootShiftRepository.class);
        private final TicketbootSaleRepository saleRepository = mock(TicketbootSaleRepository.class);
        private final TicketbootSaleItemRepository saleItemRepository = mock(TicketbootSaleItemRepository.class);
        private final TicketbootRefundRepository refundRepository = mock(TicketbootRefundRepository.class);
        private final TicketbootDashboardService service;

        private Fixture(boolean refundInSaleShift) {
            User cashier = mock(User.class);
            User refundCashier = mock(User.class);
            when(saleShift.getId()).thenReturn(shiftId);
            when(saleShift.getCashier()).thenReturn(cashier);
            when(saleShift.getOpeningAmount()).thenReturn(10000);
            when(saleShift.getClosingAmount()).thenReturn(10000);
            when(saleShift.getStatus()).thenReturn("OPEN");
            when(refundShift.getId()).thenReturn(refundShiftId);
            when(refundShift.getCashier()).thenReturn(refundCashier);
            when(refundShift.getOpeningAmount()).thenReturn(10000);
            when(refundShift.getStatus()).thenReturn("OPEN");

            UUID saleId = UUID.randomUUID();
            when(sale.getId()).thenReturn(saleId);
            when(sale.getFolio()).thenReturn("TQ-TEST-0001");
            when(sale.getTotal()).thenReturn(4000);
            when(sale.getCashAmount()).thenReturn(4000);
            when(sale.getCardAmount()).thenReturn(0);
            when(sale.getPaymentMethod()).thenReturn("CASH");
            when(sale.getStatus()).thenReturn("CANCELLED");
            when(sale.getShift()).thenReturn(saleShift);

            when(refund.getSale()).thenReturn(sale);
            when(refund.getShift()).thenReturn(refundInSaleShift ? saleShift : refundShift);
            when(refund.getId()).thenReturn(UUID.randomUUID());
            when(refund.getAmount()).thenReturn(4000);
            when(refund.getCashAmount()).thenReturn(4000);
            when(refund.getCardAmount()).thenReturn(0);
            when(refund.getPaymentMethod()).thenReturn("CASH");
            when(refund.getReason()).thenReturn("Cliente desistió");
            when(refund.getStatus()).thenReturn("COMPLETED");

            when(shiftRepository.findByIdAndCashier_Id(shiftId, cashierId))
                    .thenReturn(Optional.of(saleShift));
            when(shiftRepository.findFirstByCashier_IdAndStatusOrderByOpenedAtDesc(cashierId, "OPEN"))
                    .thenReturn(Optional.of(saleShift));
            when(shiftRepository.findFirstByCashier_IdAndStatusOrderByOpenedAtDesc(refundCashierId, "OPEN"))
                    .thenReturn(Optional.of(refundShift));
            when(saleRepository.findByShift_IdOrderByCreatedAtAscFolioAsc(shiftId))
                    .thenReturn(List.of(sale));
            when(saleRepository.findByShift_IdAndStatus(shiftId, "COMPLETED")).thenReturn(List.of());
            when(saleRepository.findByShift_IdOrderByCreatedAtAscFolioAsc(refundShiftId))
                    .thenReturn(List.of());
            when(saleRepository.findByShift_IdAndStatus(refundShiftId, "COMPLETED")).thenReturn(List.of());
            when(saleItemRepository.findBySale_Shift_Id(shiftId)).thenReturn(List.of());
            when(saleItemRepository.findBySale_Shift_Id(refundShiftId)).thenReturn(List.of());
            when(saleItemRepository.findBySale_VisitDateAndSale_Status(
                    org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq("COMPLETED")))
                    .thenReturn(List.of());
            when(refundRepository.findBySale_IdIn(List.of(saleId))).thenReturn(List.of(refund));
            when(refundRepository.findByShift_Id(shiftId))
                    .thenReturn(refundInSaleShift ? List.of(refund) : List.of());
            when(refundRepository.findByShift_Id(refundShiftId))
                    .thenReturn(refundInSaleShift ? List.of() : List.of(refund));

            service = new TicketbootDashboardService(
                    shiftRepository,
                    saleRepository,
                    saleItemRepository,
                    refundRepository,
                    mock(UserRepository.class));
        }
    }
}
