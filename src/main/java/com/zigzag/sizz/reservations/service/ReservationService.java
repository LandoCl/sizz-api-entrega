package com.zigzag.sizz.reservations.service;

import com.zigzag.sizz.admin.service.AdministrativeDocumentService;
import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.catalog.model.VisitorType;
import com.zigzag.sizz.catalog.repository.VisitorTypeRepository;
import com.zigzag.sizz.common.UuidV7;
import com.zigzag.sizz.reservations.dto.*;
import com.zigzag.sizz.reservations.model.*;
import com.zigzag.sizz.reservations.repository.ReservationDetailRepository;
import com.zigzag.sizz.reservations.repository.ReservationHistoryRepository;
import com.zigzag.sizz.reservations.repository.ReservationRepository;
import com.zigzag.sizz.reservations.repository.TimeSlotRepository;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

@Service
public class ReservationService {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String LEGACY_FORM_NOTES_PREFIX = "__SIZZ_RESERVATION_FORM_V1__:";

    private final ReservationRepository reservationRepository;
    private final ReservationDetailRepository reservationDetailRepository;
    private final ReservationHistoryRepository reservationHistoryRepository;
    private final TimeSlotRepository timeSlotRepository;
    private final VisitorTypeRepository visitorTypeRepository;
    private final UserRepository userRepository;
    private final ReservationNotificationService notificationService;
    private final ReservationFormService formService;
    private final ObjectMapper json;
    private final AdministrativeDocumentService administrativeDocuments;

    @Value("${reservation.privacy-notice-version:v1}")
    private String privacyNoticeVersion;

    public ReservationService(ReservationRepository reservationRepository,
                              ReservationDetailRepository reservationDetailRepository,
                              ReservationHistoryRepository reservationHistoryRepository,
                              TimeSlotRepository timeSlotRepository,
                              VisitorTypeRepository visitorTypeRepository,
                              UserRepository userRepository,
                              ReservationNotificationService notificationService,
                              ReservationFormService formService,
                              ObjectMapper json,
                              AdministrativeDocumentService administrativeDocuments) {
        this.reservationRepository = reservationRepository;
        this.reservationDetailRepository = reservationDetailRepository;
        this.reservationHistoryRepository = reservationHistoryRepository;
        this.timeSlotRepository = timeSlotRepository;
        this.visitorTypeRepository = visitorTypeRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.formService = formService;
        this.json = json;
        this.administrativeDocuments = administrativeDocuments;
    }

    @Transactional
    public ReservationResponse createReservation(ReservationRequest request, UUID actorId) {
        rejectLegacyFormNotes(request.notes());
        if (!Boolean.TRUE.equals(request.privacyAccepted())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Debes aceptar el aviso de privacidad");
        }
        if (request.visitorCount() <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El número de visitantes debe ser mayor a 0");
        }

        var publishedNotice = administrativeDocuments.currentNotice();
        if (publishedNotice.isPresent() && !publishedNotice.get().version().equals(request.privacyNoticeVersion())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Consulta y acepta la versión vigente del aviso de privacidad.");
        }
        String acceptedNotice = publishedNotice.map(notice -> notice.version().toString()).orElse(privacyNoticeVersion);

        // Lock pesimista sobre el time slot para evitar sobrecupo concurrente
        TimeSlot timeSlot = timeSlotRepository.findByIdForUpdate(request.timeSlotId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Horario seleccionado no encontrado"));

        // Tarea 4 (revisión): Rechazar reservas para franjas de fechas pasadas
        LocalDate today = LocalDate.now();
        LocalTime nowTime = LocalTime.now();
        if (timeSlot.getSlotDate().isBefore(today)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pueden reservar franjas de fechas pasadas");
        }
        if (timeSlot.getSlotDate().isEqual(today) && !timeSlot.getStartTime().isAfter(nowTime)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se pueden reservar franjas cuyo horario ya inició");
        }

        if (timeSlot.getActivity() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Selecciona un horario de entrada general");
        }

        ReservationFormService.ValidatedAnswers formAnswers = formService.validateAnswers(
                null, request.formVersionId(), request.answers());

        if (!timeSlot.hasCapacity(request.visitorCount())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Cupo insuficiente. Disponibles: " + timeSlot.getSlotsLeft() + ", solicitados: " + request.visitorCount());
        }

        // Tarea 10: Validar desglose usando long para evitar overflow
        if (request.details() != null && !request.details().isEmpty()) {
            long detailSum = request.details().stream().mapToLong(DetailRequest::quantity).sum();
            if (detailSum != request.visitorCount()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "La suma de visitantes por tipo (" + detailSum + ") no coincide con el total (" + request.visitorCount() + ")");
            }
            Set<UUID> visitorTypeIds = new HashSet<>();
            for (DetailRequest detail : request.details()) {
                if (!visitorTypeIds.add(detail.visitorTypeId())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se puede repetir un tipo de visitante");
                }
            }
        }

        User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
        if (actor == null) throw new AccessDeniedException("Se requiere una cuenta autenticada para crear una reservación");

        // Actualizar cupo reservado del time slot
        timeSlot.reserve(request.visitorCount());
        timeSlotRepository.save(timeSlot);

        // Crear reservación
        String folio = generateFolio();
        Instant now = Instant.now();

        Reservation reservation = new Reservation(
                folio,
                timeSlot,
                request.requesterType(),
                request.contactName().trim(),
                request.contactEmail().trim().toLowerCase(),
                request.contactPhone(),
                request.institution(),
                request.visitorCount(),
                ReservationStatus.PENDING,
                null,
                request.notes(),
                request.privacyAccepted() != null ? request.privacyAccepted() : false,
                actor,
                now,
                now
        );
        reservation.recordPrivacyConsent(acceptedNotice, now);
        reservation.setFormAnswers(formAnswers.formVersionId(), formAnswers.answersJson());

        Reservation savedReservation = reservationRepository.save(reservation);

        // Guardar detalles de desglose
        List<ReservationDetail> savedDetails = new ArrayList<>();
        if (request.details() != null && !request.details().isEmpty()) {
            for (DetailRequest detailReq : request.details()) {
                VisitorType visitorType = visitorTypeRepository.findById(detailReq.visitorTypeId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                                "Tipo de visitante no encontrado: " + detailReq.visitorTypeId()));
                if (!visitorType.isActive()) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "El tipo de visitante no está activo");
                }

                ReservationDetail detail = new ReservationDetail(savedReservation, visitorType, detailReq.quantity());
                savedDetails.add(reservationDetailRepository.save(detail));
            }
        }

        // Registrar entrada en historial de reservación
        ReservationHistory history = new ReservationHistory(
                savedReservation,
                null,
                ReservationStatus.PENDING.name(),
                actor,
                "Registro inicial de reservación",
                now
        );
        reservationHistoryRepository.save(history);

        // Enviar notificación de confirmación
        notificationService.sendRequestReceived(savedReservation);

        return toResponse(savedReservation, savedDetails);
    }

    @Transactional(readOnly = true)
    public Optional<ReservationLetterDiscountResponse> getLetterDiscount(UUID id) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación no encontrada"));
        return Optional.ofNullable(ReservationLetterDiscountResponse.fromEntity(reservation));
    }

    @Transactional
    public ReservationLetterDiscountResponse authorizeLetterDiscount(
            UUID id, ReservationLetterDiscountRequest request, UUID actorId) {
        return applyDiscount(id, request.percentage(), request.reason().strip(), actorId,
                () -> administrativeDocuments.requireOfficialLetter(request.letterNumber()));
    }

    @Transactional
    public ReservationLetterDiscountResponse authorizeUploadedLetter(UUID id,
            MultipartFile file, int percentage, boolean confirmed, UUID actorId) {
        if (!confirmed || percentage < 1 || percentage > 100) {
            throw new IllegalArgumentException("Confirma el oficio e indica un descuento de 1 a 100%.");
        }
        return applyDiscount(id, percentage, null, actorId, () -> administrativeDocuments.uploadLetter(
                UuidV7.generate().toString(), file, actorId).folio());
    }

    private ReservationLetterDiscountResponse applyDiscount(UUID id, int percentage, String reason, UUID actorId,
            Supplier<String> document) {
        Reservation reservation = reservationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación no encontrada"));
        User actor = userRepository.findById(actorId)
                .filter(user -> user.getRole() == com.zigzag.sizz.user.model.Role.ADMIN)
                .orElseThrow(() -> new AccessDeniedException("No tienes permiso para autorizar descuentos"));
        if (!isEditable(reservation.getStatus()) && reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La reservación ya no admite descuentos por oficio");
        }
        String letterNumber = document.get();
        var previous = ReservationLetterDiscountResponse.fromEntity(reservation);
        var discount = new ReservationLetterDiscountResponse(letterNumber, percentage, reason);
        if (!discount.equals(previous)) {
            reservation.authorizeLetterDiscount(letterNumber, percentage, reason);
            String status = reservation.getStatus().name();
            reservationHistoryRepository.save(new ReservationHistory(
                    reservation, status, status, actor, "Se autorizó un descuento por oficio",
                    "LETTER_DISCOUNT_AUTHORIZED", null, Instant.now()));
        }
        return discount;
    }

    @Transactional
    public ReservationResponse assignResponsible(UUID id, UUID userId, UUID actorId) {
        Reservation reservation = reservationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación no encontrada"));
        User actor = userRepository.findById(actorId)
                .filter(user -> user.getRole() == com.zigzag.sizz.user.model.Role.ADMIN)
                .orElseThrow(() -> new AccessDeniedException("No tienes permiso para asignar responsables"));
        if (!isEditable(reservation.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sólo se pueden asignar solicitudes pendientes");
        }
        User responsible = userId == null ? null : userRepository.findById(userId)
                .filter(user -> user.isActive() && user.getRole() == com.zigzag.sizz.user.model.Role.ADMIN)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Selecciona un administrador activo"));
        User previous = reservation.getResponsibleUser();
        if (!java.util.Objects.equals(previous == null ? null : previous.getId(), userId)) {
            reservation.assignResponsible(responsible);
            String status = reservation.getStatus().name();
            String reason = responsible == null ? "Se quitó el responsable de la solicitud"
                    : "Responsable asignado: " + responsible.getFirstName() + " " + responsible.getLastName();
            reservationHistoryRepository.save(new ReservationHistory(
                    reservation, status, status, actor, reason, "RESPONSIBLE_ASSIGNED", null, Instant.now()));
        }
        return toResponse(reservation, reservationDetailRepository.findByReservation(reservation));
    }

    @Transactional
    public ReservationResponse updateStatus(UUID id, UpdateReservationStatusRequest request, UUID actorId) {
        return updateStatus(id, request, actorId, true);
    }

    private ReservationResponse updateStatus(UUID id, UpdateReservationStatusRequest request, UUID actorId,
                                             boolean administrativeReview) {
        // Tarea 8: Bloquear la reserva primero para evitar doble liberación de cupo
        Reservation reservation = reservationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación no encontrada"));

        ReservationStatus prevStatus = reservation.getStatus();
        ReservationStatus nextStatus = request.newStatus();

        if (prevStatus == nextStatus) {
            List<ReservationDetail> details = reservationDetailRepository.findByReservation(reservation);
            return toResponse(reservation, details);
        }

        if (!isAllowedTransition(prevStatus, nextStatus)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Transición de estado no permitida: " + prevStatus + " → " + nextStatus);
        }
        ensureTransitionRole(reservation, nextStatus, actorId);
        if ((nextStatus == ReservationStatus.CANCELLED || nextStatus == ReservationStatus.NO_SHOW)
                && (request.reason() == null || request.reason().isBlank())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El motivo es obligatorio para cancelar o marcar inasistencia");
        }

        TimeSlot timeSlot = timeSlotRepository.findByIdForUpdate(reservation.getTimeSlot().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Franja horaria de la reservación no encontrada"));

        // Si se cancela, liberamos cupo (solo si aún está en estado cancelable)
        if (nextStatus == ReservationStatus.CANCELLED && prevStatus != ReservationStatus.CANCELLED) {
            timeSlot.release(reservation.getVisitorCount());
            timeSlotRepository.save(timeSlot);
            reservation.setCancelReason(request.reason().trim());
        }

        reservation.setStatus(nextStatus);
        Reservation updated = reservationRepository.save(reservation);

        User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
        ReservationHistory history = new ReservationHistory(
                updated,
                prevStatus.name(),
                nextStatus.name(),
                actor,
                request.reason() != null ? request.reason().trim() : "Actualización de estado",
                "STATUS_CHANGE",
                null,
                Instant.now()
        );
        reservationHistoryRepository.save(history);

        if (nextStatus == ReservationStatus.CANCELLED) {
            if (administrativeReview && isEditable(prevStatus)) {
                notificationService.sendRejection(updated);
            } else {
                notificationService.sendCancellation(updated, request.reason());
            }
        }
        if (nextStatus == ReservationStatus.CONFIRMED) {
            notificationService.sendConfirmation(updated);
        }

        List<ReservationDetail> details = reservationDetailRepository.findByReservation(updated);
        return toResponse(updated, details);
    }

    @Transactional
    public ReservationResponse cancelOwn(UUID id, String reason, UUID actorId) {
        Reservation reservation = reservationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación no encontrada"));
        if (actorId == null || reservation.getCreatedBy() == null || !reservation.getCreatedBy().getId().equals(actorId)) {
            throw new AccessDeniedException("Sólo el propietario puede cancelar desde autoservicio");
        }
        if (reservation.getStatus() != ReservationStatus.PENDING
                && reservation.getStatus() != ReservationStatus.PENDING_VALIDATION) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La reservación ya no se puede cancelar desde autoservicio");
        }
        TimeSlot slot = reservation.getTimeSlot();
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();
        if (slot.getSlotDate().isBefore(today)
                || slot.getSlotDate().isEqual(today) && !slot.getStartTime().isAfter(now)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La reservación ya inició y no se puede cancelar desde autoservicio");
        }
        return updateStatus(id, new UpdateReservationStatusRequest(ReservationStatus.CANCELLED, reason), actorId, false);
    }

    @Transactional
    public ReservationResponse updateReservation(UUID id, ReservationUpdateRequest request, UUID actorId) {
        rejectLegacyFormNotes(request.notes());
        Reservation reservation = reservationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación no encontrada"));
        checkCanModify(reservation, actorId);
        if (!isEditable(reservation.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sólo se pueden editar reservaciones pendientes");
        }
        if (request.reason() == null || request.reason().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El motivo del cambio es obligatorio");
        }

        int nextCount = request.visitorCount() == null ? reservation.getVisitorCount() : request.visitorCount();
        List<VisitorType> types = new ArrayList<>();
        List<ReservationDetail> previousDetails = reservationDetailRepository.findByReservation(reservation);
        if (request.details() == null && nextCount != reservation.getVisitorCount() && !previousDetails.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Debes enviar un nuevo desglose al cambiar el total de visitantes");
        }
        if (request.details() != null) {
            if (!request.details().isEmpty()) {
                long sum = request.details().stream().mapToLong(DetailRequest::quantity).sum();
                if (sum != nextCount) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El desglose debe sumar el total de visitantes");
            }
            Set<UUID> seen = new HashSet<>();
            for (DetailRequest detail : request.details()) {
                if (!seen.add(detail.visitorTypeId())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se puede repetir un tipo de visitante");
                VisitorType type = visitorTypeRepository.findById(detail.visitorTypeId())
                        .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Tipo de visitante no encontrado"));
                if (!type.isActive()) throw new ResponseStatusException(HttpStatus.CONFLICT, "El tipo de visitante no está activo");
                types.add(type);
            }
        }

        if (request.contactName() != null && request.contactName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El nombre de contacto no puede estar vacío");
        }
        if (request.contactEmail() != null && request.contactEmail().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El correo de contacto no puede estar vacío");
        }
        Map<String, Object> changes = new LinkedHashMap<>();
        String nextName = trim(request.contactName());
        String nextEmail = normalizeEmail(request.contactEmail());
        String nextPhone = trim(request.contactPhone());
        String nextInstitution = trim(request.institution());
        String nextNotes = trim(request.notes());
        addChange(changes, "contactName", reservation.getContactName(), nextName);
        addChange(changes, "contactEmail", reservation.getContactEmail(), nextEmail);
        addChange(changes, "contactPhone", reservation.getContactPhone(), nextPhone);
        addChange(changes, "institution", reservation.getInstitution(), nextInstitution);
        addChange(changes, "notes", reservation.getNotes(), nextNotes);
        addChange(changes, "visitorCount", reservation.getVisitorCount(), request.visitorCount());

        int difference = nextCount - reservation.getVisitorCount();
        TimeSlot slot = timeSlotRepository.findByIdForUpdate(reservation.getTimeSlot().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Franja horaria de la reservación no encontrada"));
        if (difference > 0) {
            if (!slot.hasCapacity(difference)) throw new ResponseStatusException(HttpStatus.CONFLICT, "Cupo insuficiente para aumentar los visitantes");
            slot.reserve(difference);
        } else if (difference < 0) {
            slot.release(-difference);
        }
        if (difference != 0) timeSlotRepository.save(slot);

        reservation.updateContact(nextName, nextEmail, nextPhone, nextInstitution, nextNotes);
        if (difference != 0) reservation.updateVisitorCount(nextCount);

        if (request.details() != null) {
            List<Map<String, Object>> oldDetailValues = previousDetails.stream().map(detail -> Map.<String, Object>of(
                    "visitorTypeId", detail.getVisitorType().getId(), "quantity", detail.getQuantity())).toList();
            reservationDetailRepository.deleteByReservation(reservation);
            List<ReservationDetail> updatedDetails = new ArrayList<>();
            for (int index = 0; index < request.details().size(); index++) {
                ReservationDetail detail = new ReservationDetail(reservation, types.get(index), request.details().get(index).quantity());
                updatedDetails.add(reservationDetailRepository.save(detail));
            }
            List<Map<String, Object>> newDetailValues = updatedDetails.stream().map(detail -> Map.<String, Object>of(
                    "visitorTypeId", detail.getVisitorType().getId(), "quantity", detail.getQuantity())).toList();
            changes.put("details", change(oldDetailValues, newDetailValues));
        }
        if (changes.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se indicaron cambios para la reservación");
        Reservation saved = reservationRepository.save(reservation);
        saveAudit(saved, actorId, request.reason().trim(), "RESERVATION_UPDATED", changes);
        List<ReservationDetail> details = reservationDetailRepository.findByReservation(saved);
        return toResponse(saved, details);
    }

    @Transactional
    public ReservationResponse reschedule(UUID id, RescheduleReservationRequest request, UUID actorId) {
        Reservation reservation = reservationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación no encontrada"));
        checkCanModify(reservation, actorId);
        if (!isEditable(reservation.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Sólo se pueden reprogramar reservaciones pendientes");
        }
        UUID oldSlotId = reservation.getTimeSlot().getId();
        if (oldSlotId.equals(request.timeSlotId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La nueva franja debe ser distinta a la actual");
        }

        Map<UUID, TimeSlot> lockedSlots = new LinkedHashMap<>();
        List<UUID> slotIds = java.util.stream.Stream.of(oldSlotId, request.timeSlotId()).sorted().toList();
        for (UUID slotId : slotIds) {
            TimeSlot slot = timeSlotRepository.findByIdForUpdate(slotId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Franja horaria no encontrada"));
            lockedSlots.put(slotId, slot);
        }
        TimeSlot oldSlot = lockedSlots.get(oldSlotId);
        TimeSlot newSlot = lockedSlots.get(request.timeSlotId());
        validateFutureReservableSlot(newSlot);
        if (newSlot.getActivity() != null && !java.util.Objects.equals(newSlot.getActivity().getId(),
                reservation.getActivity() == null ? null : reservation.getActivity().getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La nueva franja debe pertenecer a la misma actividad");
        }
        if (!newSlot.hasCapacity(reservation.getVisitorCount())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cupo insuficiente en la nueva franja");
        }

        oldSlot.release(reservation.getVisitorCount());
        newSlot.reserve(reservation.getVisitorCount());
        reservation.setTimeSlot(newSlot);
        timeSlotRepository.save(oldSlot);
        timeSlotRepository.save(newSlot);
        Reservation saved = reservationRepository.save(reservation);
        Map<String, Object> oldSlotValues = Map.of("id", oldSlotId, "date", lockedSlots.get(oldSlotId).getSlotDate(),
                "startTime", lockedSlots.get(oldSlotId).getStartTime(), "endTime", lockedSlots.get(oldSlotId).getEndTime());
        Map<String, Object> newSlotValues = Map.of("id", newSlot.getId(), "date", newSlot.getSlotDate(),
                "startTime", newSlot.getStartTime(), "endTime", newSlot.getEndTime());
        saveAudit(saved, actorId, request.reason(), "RESCHEDULED",
                Map.of("timeSlot", change(oldSlotValues, newSlotValues)));
        return toResponse(saved, reservationDetailRepository.findByReservation(saved));
    }

    /**
     * Tarea 4: Validar propiedad o rol autorizado antes de devolver datos.
     * Si actorId es null o el usuario no es ADMIN, solo el creador puede ver la reserva.
     */
    @Transactional(readOnly = true)
    public ReservationResponse getById(UUID id, UUID actorId) {
        Reservation reservation = reservationRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación no encontrada"));
        checkOwnership(reservation, actorId);
        List<ReservationDetail> details = reservationDetailRepository.findByReservation(reservation);
        return toResponse(reservation, details);
    }

    /**
     * Tarea 4: Validar propiedad o rol autorizado antes de devolver datos por folio.
     */
    @Transactional(readOnly = true)
    public ReservationResponse getByFolio(String folio, UUID actorId) {
        Reservation reservation = reservationRepository.findByFolio(folio)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación con folio " + folio + " no encontrada"));
        checkOwnership(reservation, actorId);
        List<ReservationDetail> details = reservationDetailRepository.findByReservation(reservation);
        return toResponse(reservation, details);
    }

    @Transactional(readOnly = true)
    public Page<ReservationResponse> listReservations(ReservationStatus status, LocalDate fromDate, LocalDate toDate,
                                                       UUID activityId, RequesterType requesterType, String search,
                                                       Pageable pageable) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "fromDate no puede ser posterior a toDate");
        }
        Pageable safePageable = safePageable(pageable);
        Specification<Reservation> filters = (root, query, builder) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (status != null) predicates.add(builder.equal(root.get("status"), status));
            if (requesterType != null) predicates.add(builder.equal(root.get("requesterType"), requesterType));
            if (fromDate != null || toDate != null || activityId != null) {
                var slot = root.join("timeSlot");
                if (fromDate != null) predicates.add(builder.greaterThanOrEqualTo(slot.get("slotDate"), fromDate));
                if (toDate != null) predicates.add(builder.lessThanOrEqualTo(slot.get("slotDate"), toDate));
                if (activityId != null) predicates.add(builder.equal(root.get("activity").get("id"), activityId));
            }
            if (search != null && !search.isBlank()) {
                String term = "%" + search.trim().toLowerCase().replace("\\", "\\\\")
                        .replace("%", "\\%").replace("_", "\\_") + "%";
                predicates.add(builder.or(
                        builder.like(builder.lower(root.get("folio")), term, '\\'),
                        builder.like(builder.lower(root.get("contactName")), term, '\\'),
                        builder.like(builder.lower(root.get("contactEmail")), term, '\\'),
                        builder.like(builder.lower(root.get("institution")), term, '\\')));
            }
            return builder.and(predicates.toArray(jakarta.persistence.criteria.Predicate[]::new));
        };
        Page<Reservation> page = reservationRepository.findAll(filters, safePageable);

        return page.map(r -> {
            List<ReservationDetail> details = reservationDetailRepository.findByReservation(r);
            return ReservationResponse.fromEntity(r, details);
        });
    }

    @Transactional(readOnly = true)
    public Page<ReservationResponse> listMine(UUID actorId, Pageable pageable) {
        if (actorId == null) throw new AccessDeniedException("Debes estar autenticado para ver tus reservaciones");
        Page<Reservation> page = reservationRepository.findByCreatedBy_Id(actorId, safePageable(pageable));
        return page.map(r -> ReservationResponse.fromEntity(r, reservationDetailRepository.findByReservation(r)));
    }

    @Transactional(readOnly = true)
    public ReservationFormResponses.Answers getAnswers(UUID reservationId, UUID actorId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación no encontrada"));
        checkOwnership(reservation, actorId);
        return formService.decodeAnswers(reservation.getId(), reservation.getFormVersionId(), reservation.getAnswersJson(),
                reservation.getPrivacyNoticeVersion(), reservation.getPrivacyAcceptedAt());
    }

    @Transactional(readOnly = true)
    public List<ReservationNotificationResponse> getNotifications(UUID reservationId, UUID actorId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación no encontrada"));
        checkOwnership(reservation, actorId);
        return notificationService.getForReservation(reservationId);
    }

    @Transactional
    public ReservationNotificationResponse retryNotification(UUID notificationId) {
        return notificationService.retry(notificationId);
    }

    @Transactional(readOnly = true)
    public List<ReservationAdminNotificationResponse> getAdminNotifications(UUID reservationId, UUID actorId) {
        User actor = actorId == null ? null : userRepository.findById(actorId).orElse(null);
        if (actor == null || actor.getRole() != com.zigzag.sizz.user.model.Role.ADMIN) {
            throw new AccessDeniedException("Sólo ADMIN puede consultar detalles internos de notificación");
        }
        if (!reservationRepository.existsById(reservationId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación no encontrada");
        }
        return notificationService.getAdminForReservation(reservationId);
    }

    /**
     * Tarea 4 + 13: Validar propiedad y devolver DTOs de historial en lugar de entidades JPA.
     */
    @Transactional(readOnly = true)
    public List<ReservationHistoryResponse> getHistory(UUID reservationId, UUID actorId) {
        Reservation reservation = reservationRepository.findById(reservationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reservación no encontrada"));
        checkOwnership(reservation, actorId);
        return reservationHistoryRepository.findByReservationOrderByCreatedAtDesc(reservation)
                .stream()
                .map(ReservationHistoryResponse::fromEntity)
                .toList();
    }

    /**
     * Tarea 4: Verificar que el actor sea el creador de la reserva o tenga rol ADMIN.
     * Si actorId es null (usuario no autenticado), se deniega el acceso.
     */
    private void checkOwnership(Reservation reservation, UUID actorId) {
        if (actorId == null) {
            throw new AccessDeniedException("Debes estar autenticado para ver esta reservación");
        }
        User actor = userRepository.findById(actorId).orElse(null);
        if (actor == null) {
            throw new AccessDeniedException("Usuario no encontrado");
        }
        // ADMIN puede ver todo
        if (actor.getRole() == com.zigzag.sizz.user.model.Role.ADMIN
                || actor.getRole() == com.zigzag.sizz.user.model.Role.SCHOLARSHIP_MANAGER
                || actor.getRole() == com.zigzag.sizz.user.model.Role.REPORT) {
            return;
        }
        // Solo el creador puede ver su propia reserva
        User createdBy = reservation.getCreatedBy();
        if (createdBy == null || !createdBy.getId().equals(actorId)) {
            throw new AccessDeniedException("No tienes permiso para ver esta reservación");
        }
    }

    private void checkCanModify(Reservation reservation, UUID actorId) {
        if (actorId == null) throw new AccessDeniedException("Debes estar autenticado para modificar esta reservación");
        User actor = userRepository.findById(actorId).orElseThrow(() -> new AccessDeniedException("Usuario no encontrado"));
        if (actor.getRole() == com.zigzag.sizz.user.model.Role.ADMIN
                || actor.getRole() == com.zigzag.sizz.user.model.Role.SCHOLARSHIP_MANAGER) return;
        if (reservation.getCreatedBy() == null || !reservation.getCreatedBy().getId().equals(actorId)) {
            throw new AccessDeniedException("No tienes permiso para modificar esta reservación");
        }
    }

    private boolean isAllowedTransition(ReservationStatus previous, ReservationStatus next) {
        return switch (previous) {
            case PENDING -> next == ReservationStatus.PENDING_VALIDATION || next == ReservationStatus.CONFIRMED || next == ReservationStatus.CANCELLED;
            case PENDING_VALIDATION -> next == ReservationStatus.CONFIRMED || next == ReservationStatus.CANCELLED;
            case CONFIRMED -> next == ReservationStatus.ATTENDED || next == ReservationStatus.NO_SHOW || next == ReservationStatus.CANCELLED;
            case ATTENDED, CANCELLED, NO_SHOW -> false;
        };
    }

    private void ensureTransitionRole(Reservation reservation, ReservationStatus next, UUID actorId) {
        User actor = actorId == null ? null : userRepository.findById(actorId).orElse(null);
        if (actor == null) throw new AccessDeniedException("Usuario autenticado no encontrado");
        boolean owner = reservation.getCreatedBy() != null && reservation.getCreatedBy().getId().equals(actorId);
        boolean reservationManager = actor.getRole() == com.zigzag.sizz.user.model.Role.ADMIN
                || actor.getRole() == com.zigzag.sizz.user.model.Role.SCHOLARSHIP_MANAGER;
        boolean attendanceManager = actor.getRole() == com.zigzag.sizz.user.model.Role.ADMIN
                || actor.getRole() == com.zigzag.sizz.user.model.Role.CONTROL;
        if (next == ReservationStatus.CANCELLED && (owner || reservationManager)) return;
        if ((next == ReservationStatus.ATTENDED || next == ReservationStatus.NO_SHOW) && attendanceManager) return;
        if ((next == ReservationStatus.PENDING_VALIDATION || next == ReservationStatus.CONFIRMED) && reservationManager) return;
        throw new AccessDeniedException("El rol no puede realizar esta transición de reservación");
    }

    private boolean isEditable(ReservationStatus status) {
        return status == ReservationStatus.PENDING || status == ReservationStatus.PENDING_VALIDATION;
    }

    private void validateFutureReservableSlot(TimeSlot slot) {
        if (slot.getSlotDate().isBefore(LocalDate.now())
                || slot.getSlotDate().isEqual(LocalDate.now()) && !slot.getStartTime().isAfter(LocalTime.now())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La nueva franja debe ser futura");
        }
        Activity activity = slot.getActivity();
        if (activity != null && (!activity.isActive() || !activity.isReservable())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La actividad de la nueva franja no acepta reservaciones");
        }
    }

    private Pageable safePageable(Pageable pageable) {
        if (pageable == null || pageable.isUnpaged()) return PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
        if (pageable.getPageSize() < 1 || pageable.getPageSize() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El tamaño de página debe estar entre 1 y 100");
        }
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by(Sort.Direction.DESC, "id")));
    }

    private void saveAudit(Reservation reservation, UUID actorId, String reason, String action, Map<String, Object> changes) {
        User actor = actorId == null ? null : userRepository.findById(actorId).orElse(null);
        String encoded;
        try { encoded = json.writeValueAsString(changes); }
        catch (Exception exception) { throw new IllegalStateException("No se pudo serializar la auditoría de la reservación", exception); }
        reservationHistoryRepository.save(new ReservationHistory(reservation, reservation.getStatus().name(),
                reservation.getStatus().name(), actor, reason, action, encoded, Instant.now()));
    }

    private void addChange(Map<String, Object> changes, String field, Object previous, Object next) {
        if (next != null && !java.util.Objects.equals(previous, next)) changes.put(field, change(previous, next));
    }

    private Map<String, Object> change(Object previous, Object next) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("from", previous);
        values.put("to", next);
        return values;
    }

    private String trim(String value) { return value == null ? null : value.trim(); }

    private String normalizeEmail(String value) { return value == null ? null : value.trim().toLowerCase(); }

    private void rejectLegacyFormNotes(String notes) {
        if (notes != null && notes.startsWith(LEGACY_FORM_NOTES_PREFIX)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Las respuestas dinámicas deben enviarse en formVersionId y answers, no dentro de notes");
        }
    }

    private ReservationResponse toResponse(Reservation reservation, List<ReservationDetail> details) {
        Map<String, Object> answers = formService.decodeAnswers(reservation.getId(), reservation.getFormVersionId(),
                reservation.getAnswersJson(), reservation.getPrivacyNoticeVersion(), reservation.getPrivacyAcceptedAt()).answers();
        return ReservationResponse.fromEntity(reservation, details, answers);
    }

    private String generateFolio() {
        String folio;
        do {
            String random = String.format("%04d", RANDOM.nextInt(10000));
            folio = "RV-" + LocalDate.now().format(DATE_FMT) + "-" + random;
        } while (reservationRepository.existsByFolio(folio));
        return folio;
    }
}
