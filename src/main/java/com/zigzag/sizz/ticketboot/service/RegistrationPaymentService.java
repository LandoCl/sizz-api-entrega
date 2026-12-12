package com.zigzag.sizz.ticketboot.service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.zigzag.sizz.events.model.Event;
import com.zigzag.sizz.events.model.EventStatus;
import com.zigzag.sizz.events.model.Participant;
import com.zigzag.sizz.events.repository.EventRepository;
import com.zigzag.sizz.events.repository.ParticipantRepository;
import com.zigzag.sizz.events.repository.RegistrationFormRepository;
import com.zigzag.sizz.ticketboot.dto.TicketbootRegistrationPaymentRequest;
import com.zigzag.sizz.ticketboot.dto.TicketbootRegistrationResponse;
import com.zigzag.sizz.ticketboot.dto.TicketbootSaleResponse;
import com.zigzag.sizz.ticketboot.model.TicketbootSale;
import com.zigzag.sizz.ticketboot.model.TicketbootShift;
import com.zigzag.sizz.ticketboot.repository.TicketbootSaleRepository;

// Cobro en taquilla de las inscripciones a eventos con costo, por su folio EV-
@Service
public class RegistrationPaymentService {

    private static final ZoneId ZONE = ZoneId.of("America/Mexico_City");

    private final TicketbootSaleService saleService;
    private final TicketbootSaleRepository saleRepository;
    private final ParticipantRepository participantRepository;
    private final RegistrationFormRepository formRepository;
    private final EventRepository eventRepository;

    public RegistrationPaymentService(
            TicketbootSaleService saleService,
            TicketbootSaleRepository saleRepository,
            ParticipantRepository participantRepository,
            RegistrationFormRepository formRepository,
            EventRepository eventRepository) {
        this.saleService = saleService;
        this.saleRepository = saleRepository;
        this.participantRepository = participantRepository;
        this.formRepository = formRepository;
        this.eventRepository = eventRepository;
    }

    @Transactional(readOnly = true)
    public TicketbootRegistrationResponse find(String folio) {
        Participant participant = participantRepository.findByFolio(folio.trim().toUpperCase())
                .orElseThrow(this::notFound);
        Event event = eventOf(participant);
        String saleFolio = saleRepository.findFirstByParticipantIdAndStatus(participant.getId(), "COMPLETED")
                .map(TicketbootSale::getFolio)
                .orElse(null);
        return new TicketbootRegistrationResponse(participant.getFolio(), participant.getName(),
                event.getTitle(), event.getStartDate(), amountCentsOf(event), saleFolio);
    }

    @Transactional
    public TicketbootSaleResponse pay(UUID cashierId, String folio, TicketbootRegistrationPaymentRequest request) {
        TicketbootShift shift = saleService.requireOpenShift(cashierId);
        Participant participant = participantRepository.findByFolioForUpdate(folio.trim().toUpperCase())
                .orElseThrow(this::notFound);
        if (saleRepository.findFirstByParticipantIdAndStatus(participant.getId(), "COMPLETED").isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Esta inscripción ya está pagada.");
        }
        int amount = amountCentsOf(eventOf(participant));
        if (amount == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El evento es gratuito, no hay nada que cobrar.");
        }
        saleService.validatePayment(request.paymentMethod(), request.cashAmountCents(), request.cardAmountCents(), amount);

        // Sin boletos: la venta solo registra el pago para que entre en el corte de caja
        TicketbootSale sale = new TicketbootSale(
                saleService.createFolio(),
                shift,
                shift.getCashier(),
                LocalDate.now(ZONE),
                request.paymentMethod(),
                request.cashAmountCents(),
                request.cardAmountCents(),
                amount,
                "COMPLETED"
        );
        sale.linkParticipant(participant.getId());
        return saleService.toSaleResponse(saleRepository.save(sale), 0, null);
    }

    private Event eventOf(Participant participant) {
        return formRepository.findById(participant.getFormId())
                .flatMap(form -> eventRepository.findById(form.getEventId()))
                .orElseThrow(this::notFound);
    }

    // Taquilla y eventos usan centavos; solo se cobra un evento publicado o ya cerrado
    private int amountCentsOf(Event event) {
        if (event.getStatus() == EventStatus.CANCELLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El evento está cancelado, no se puede cobrar.");
        }
        if (event.getStatus() == EventStatus.DRAFT) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El evento no está publicado.");
        }
        if (event.getCostCents() > SaleService.MAX_TOTAL) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El costo del evento excede el máximo que cobra taquilla.");
        }
        return (int) event.getCostCents();
    }

    private ResponseStatusException notFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No se encontró la inscripción.");
    }
}
