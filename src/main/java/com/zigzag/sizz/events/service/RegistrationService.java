package com.zigzag.sizz.events.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.zigzag.sizz.auth.service.EmailService;
import com.zigzag.sizz.events.dto.ParticipantResponse;
import com.zigzag.sizz.events.dto.RegistrationRequest;
import com.zigzag.sizz.events.dto.RegistrationResponse;
import com.zigzag.sizz.events.model.EventStatus;
import com.zigzag.sizz.events.model.Participant;
import com.zigzag.sizz.events.model.RegistrationForm;
import com.zigzag.sizz.events.repository.EventRepository;
import com.zigzag.sizz.events.repository.ParticipantRepository;
import com.zigzag.sizz.events.repository.RegistrationFormRepository;

@Service
public class RegistrationService {

    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);
    private static final ZoneId ZONE = ZoneId.of("America/Mexico_City");

    private final EventRepository eventRepository;
    private final RegistrationFormRepository formRepository;
    private final ParticipantRepository participantRepository;
    private final EmailService emailService;
    private final EventFormService eventFormService;
    private final EventDocumentStorage documentStorage;

    public RegistrationService(EventRepository eventRepository, RegistrationFormRepository formRepository,
            ParticipantRepository participantRepository, EmailService emailService, EventFormService eventFormService, EventDocumentStorage documentStorage) {
        this.eventRepository = eventRepository;
        this.formRepository = formRepository;
        this.participantRepository = participantRepository;
        this.emailService = emailService;
        this.eventFormService = eventFormService;
        this.documentStorage = documentStorage;
    }

    @Transactional
    public RegistrationResponse register(UUID eventId, RegistrationRequest request, Map<UUID, MultipartFile> files) {
        // Un borrador responde igual que un evento que no existe
        var event = eventRepository.findByIdForUpdate(eventId)
                .filter(e -> e.getStatus() == EventStatus.PUBLISHED)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El evento no existe."));

        // Si no tiene fecha de fin, cuenta la de inicio
        Instant reference = event.getEndDate() != null ? event.getEndDate() : event.getStartDate();
        if (reference != null && reference.isBefore(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este evento ya terminó.");
        }
        if (event.getClosesAt() != null && event.getClosesAt().isBefore(Instant.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Las inscripciones de este evento están cerradas.");
        }

        // El formulario de inscripción se crea la primera vez que alguien se inscribe
        var form = formRepository.findByEventId(eventId)
                .orElseGet(() -> formRepository.save(new RegistrationForm(eventId)));
        if (!form.isOpen() || (form.getClosesAt() != null && form.getClosesAt().isBefore(Instant.now()))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Las inscripciones de este evento están cerradas.");
        }
        var answers = eventFormService.validateAnswers(form.getId(), request.answers(), files);
        if (event.getCapacity() != null && participantRepository.countByFormId(form.getId()) >= event.getCapacity()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El evento ya no tiene lugares disponibles.");
        }

        String email = request.email().trim().toLowerCase();
        if (participantRepository.existsByFormIdAndEmailIgnoreCase(form.getId(), email)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este correo ya está inscrito en el evento.");
        }

        // Folio: EV-AAAAMMDD-NNNN, con el consecutivo del día
        String prefix = "EV-" + LocalDate.now(ZONE).format(DateTimeFormatter.BASIC_ISO_DATE) + "-";
        String folio = prefix + String.format("%04d", participantRepository.countByFolioStartingWith(prefix) + 1);

        var participant = participantRepository.saveAndFlush(
                new Participant(form.getId(), folio, request.name().trim(), email, blankToNull(request.phone())));
        eventFormService.saveAnswers(participant.getId(), answers);

        boolean emailSent = false;
        try {
            emailService.sendEventRegistration(email, participant.getName(), event.getTitle(), folio);
            emailSent = true;
        } catch (Exception exception) {
            // La inscripción ya quedó guardada: un fallo del correo no debe cancelarla
            log.warn("No se pudo enviar el correo de inscripción a {}", email, exception);
        }
        return new RegistrationResponse(folio, event.getTitle(), email, emailSent);
    }

    @Transactional(readOnly = true)
    public List<ParticipantResponse> list(UUID eventId) {
        if (!eventRepository.existsById(eventId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "El evento no existe.");
        }
        var form = formRepository.findByEventId(eventId);
        if (form.isEmpty()) {
            return List.of();
        }
        var participants = participantRepository.findByFormIdOrderByRegisteredAtDesc(form.get().getId());
        var answers = eventFormService.answersFor(form.get().getId(),
                participants.stream().map(Participant::getId).toList());
        var paid = participantRepository.findPaidIds(form.get().getId());
        return participants.stream()
                .map(p -> ParticipantResponse.fromEntity(p, answers.getOrDefault(p.getId(), List.of()), paid.contains(p.getId())))
                .toList();
    }

    // Solo la consola: el documento se ve en el navegador y no se guarda en caché
    @Transactional(readOnly = true)
    public ResponseEntity<Resource> document(UUID eventId, UUID participantId, UUID fieldId) {
        var form = formRepository.findByEventId(eventId).orElseThrow(this::documentNotFound);
        var participant = participantRepository.findById(participantId)
                .filter(p -> p.getFormId().equals(form.getId()))
                .orElseThrow(this::documentNotFound);
        String key = eventFormService.documentKey(participant.getId(), fieldId).orElseThrow(this::documentNotFound);
        var resource = documentStorage.load(key);
        if (resource == null) {
            throw documentNotFound();
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(EventDocumentStorage.mediaTypeOf(key)))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline")
                .body(resource);
    }

    private ResponseStatusException documentNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "El documento no existe.");
    }

    private String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
