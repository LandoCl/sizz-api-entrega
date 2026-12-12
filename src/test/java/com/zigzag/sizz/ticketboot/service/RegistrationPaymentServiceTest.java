package com.zigzag.sizz.ticketboot.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.zigzag.sizz.admin.service.MuseumCapacity;
import com.zigzag.sizz.catalog.repository.TariffRepository;
import com.zigzag.sizz.events.model.Event;
import com.zigzag.sizz.events.model.EventStatus;
import com.zigzag.sizz.events.model.Participant;
import com.zigzag.sizz.events.model.RegistrationForm;
import com.zigzag.sizz.events.repository.EventRepository;
import com.zigzag.sizz.events.repository.ParticipantRepository;
import com.zigzag.sizz.events.repository.RegistrationFormRepository;
import com.zigzag.sizz.ticketboot.dto.TicketbootRegistrationPaymentRequest;
import com.zigzag.sizz.ticketboot.model.TicketbootSale;
import com.zigzag.sizz.ticketboot.model.TicketbootShift;
import com.zigzag.sizz.ticketboot.repository.GuideTicketAccessRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootRefundRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootSaleItemRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootSaleRepository;
import com.zigzag.sizz.ticketboot.repository.TicketbootShiftRepository;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;

class RegistrationPaymentServiceTest {

    @Test
    void paysEventWithCentsInCash() {
        TestContext context = new TestContext(EventStatus.PUBLISHED, 4205);

        var response = context.service.pay(context.cashierId, "ev-20261211-0001",
                new TicketbootRegistrationPaymentRequest("CASH", 4205, 0));

        assertEquals(4205, response.total());
        assertEquals(4205, response.cashAmount());
        assertEquals(0, response.cardAmount());
    }

    @Test
    void paysEventWithMixedPayment() {
        TestContext context = new TestContext(EventStatus.PUBLISHED, 5000);

        var response = context.service.pay(context.cashierId, "EV-20261211-0001",
                new TicketbootRegistrationPaymentRequest("MIXED", 2000, 3000));

        assertEquals(5000, response.total());
        assertEquals(2000, response.cashAmount());
        assertEquals(3000, response.cardAmount());
    }

    @Test
    void rejectsPaymentOfCancelledEventWithoutCreatingSale() {
        TestContext context = new TestContext(EventStatus.CANCELLED, 5000);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> context.service.pay(context.cashierId, "EV-20261211-0001",
                        new TicketbootRegistrationPaymentRequest("CASH", 5000, 0)));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(context.saleRepository, never()).save(any(TicketbootSale.class));
    }

    @Test
    void rejectsSecondPaymentOfSameRegistration() {
        TestContext context = new TestContext(EventStatus.PUBLISHED, 5000);
        when(context.saleRepository.findFirstByParticipantIdAndStatus(context.participant.getId(), "COMPLETED"))
                .thenReturn(Optional.of(mock(TicketbootSale.class)));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> context.service.pay(context.cashierId, "EV-20261211-0001",
                        new TicketbootRegistrationPaymentRequest("CASH", 5000, 0)));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(context.saleRepository, never()).save(any(TicketbootSale.class));
    }

    @Test
    void rejectsPaymentOfFreeEvent() {
        TestContext context = new TestContext(EventStatus.PUBLISHED, 0);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> context.service.pay(context.cashierId, "EV-20261211-0001",
                        new TicketbootRegistrationPaymentRequest("CASH", 0, 0)));

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(context.saleRepository, never()).save(any(TicketbootSale.class));
    }

    private static final class TestContext {
        private final UUID cashierId = UUID.randomUUID();
        private final TicketbootSaleRepository saleRepository = mock(TicketbootSaleRepository.class);
        private final Participant participant;
        private final RegistrationPaymentService service;

        private TestContext(EventStatus status, long costCents) {
            User cashier = mock(User.class);
            TicketbootShift shift = mock(TicketbootShift.class);
            TicketbootShiftRepository shiftRepository = mock(TicketbootShiftRepository.class);
            ParticipantRepository participantRepository = mock(ParticipantRepository.class);
            RegistrationFormRepository formRepository = mock(RegistrationFormRepository.class);
            EventRepository eventRepository = mock(EventRepository.class);
            Event event = mock(Event.class);
            RegistrationForm form = new RegistrationForm(UUID.randomUUID());
            participant = new Participant(form.getId(), "EV-20261211-0001", "Luis", "luis@example.com", null);

            when(cashier.getId()).thenReturn(cashierId);
            when(shift.getCashier()).thenReturn(cashier);
            when(shiftRepository.findFirstByCashier_IdAndStatusAndIdIsNotNullOrderByOpenedAtDesc(cashierId, "OPEN"))
                    .thenReturn(Optional.of(shift));
            when(event.getStatus()).thenReturn(status);
            when(event.getCostCents()).thenReturn(costCents);
            when(participantRepository.findByFolioForUpdate("EV-20261211-0001")).thenReturn(Optional.of(participant));
            when(formRepository.findById(form.getId())).thenReturn(Optional.of(form));
            when(eventRepository.findById(form.getEventId())).thenReturn(Optional.of(event));
            when(saleRepository.findFirstByParticipantIdAndStatus(participant.getId(), "COMPLETED"))
                    .thenReturn(Optional.empty());
            when(saleRepository.save(any(TicketbootSale.class))).thenAnswer(invocation -> invocation.getArgument(0));

            TicketbootSaleService saleService = new TicketbootSaleService(
                    shiftRepository,
                    saleRepository,
                    mock(TicketbootSaleItemRepository.class),
                    mock(TicketbootRefundRepository.class),
                    mock(TariffRepository.class),
                    mock(UserRepository.class),
                    mock(GuideTicketAccessRepository.class),
                    mock(MuseumCapacity.class));
            service = new RegistrationPaymentService(
                    saleService, saleRepository, participantRepository, formRepository, eventRepository);
        }
    }
}
