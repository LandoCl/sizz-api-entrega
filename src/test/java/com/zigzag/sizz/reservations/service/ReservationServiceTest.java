package com.zigzag.sizz.reservations.service;

import com.zigzag.sizz.admin.service.AdministrativeDocumentService;

import com.zigzag.sizz.catalog.model.VisitorType;
import com.zigzag.sizz.catalog.repository.VisitorTypeRepository;
import com.zigzag.sizz.reservations.dto.*;
import com.zigzag.sizz.reservations.model.*;
import com.zigzag.sizz.reservations.repository.ReservationDetailRepository;
import com.zigzag.sizz.reservations.repository.ReservationHistoryRepository;
import com.zigzag.sizz.reservations.repository.ReservationRepository;
import com.zigzag.sizz.reservations.repository.TimeSlotRepository;
import com.zigzag.sizz.user.repository.UserRepository;
import com.zigzag.sizz.user.model.Role;
import com.zigzag.sizz.user.model.User;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationServiceTest {

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private ReservationDetailRepository reservationDetailRepository;
    @Mock
    private ReservationHistoryRepository reservationHistoryRepository;
    @Mock
    private TimeSlotRepository timeSlotRepository;
    @Mock
    private VisitorTypeRepository visitorTypeRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ReservationNotificationService notificationService;
    @Mock
    private ReservationFormService formService;
    @Mock
    private ObjectMapper objectMapper;

    @Mock
    private AdministrativeDocumentService administrativeDocuments;

    @InjectMocks
    private ReservationService reservationService;

    private TimeSlot timeSlot;
    private VisitorType visitorTypeAdult;
    private VisitorType visitorTypeChild;

    @BeforeEach
    void setUp() {
        timeSlot = new TimeSlot(
                null,
                LocalTime.of(10, 0),
                LocalTime.of(11, 0),
                30,
                10,
                "AVAILABLE",
                Instant.now(),
                LocalDate.now().plusDays(10)
        );
        visitorTypeAdult = new VisitorType("ADULTO", "Adulto general", true);
        visitorTypeChild = new VisitorType("INFANTIL", "Niño de 3 a 12 años", true);
        lenient().when(formService.validateAnswers(any(), any(), any()))
                .thenReturn(new ReservationFormService.ValidatedAnswers(null, null));
        lenient().when(formService.decodeAnswers(any(), any(), any(), any(), any()))
                .thenReturn(new ReservationFormResponses.Answers(null, null, null, null, Map.of()));
    }

    @Test
    void unconfirmedLetterCannotAuthorizeDiscount() {
        assertThrows(IllegalArgumentException.class, () -> reservationService.authorizeUploadedLetter(
                UUID.randomUUID(), null, 10, false, UUID.randomUUID()));
        verifyNoInteractions(administrativeDocuments, reservationRepository);
    }

    @Test
    void authorizingDiscountRecordsItOnceWithoutChangingTheReservationStatus() {
        var reviewer = new User("revisor@sizz.test", "Ana", "López", "hash", Role.ADMIN, Instant.now());
        var reservation = new Reservation("RV-20261125-0001", timeSlot, RequesterType.SCHOOL,
                "Contacto", "contacto@sizz.test", null, null, 10, ReservationStatus.PENDING,
                null, null, true, reviewer, Instant.now(), Instant.now());
        when(reservationRepository.findByIdForUpdate(reservation.getId())).thenReturn(Optional.of(reservation));
        when(userRepository.findById(reviewer.getId())).thenReturn(Optional.of(reviewer));
        when(administrativeDocuments.requireOfficialLetter(" OF-2026-01 ")).thenReturn("OF-2026-01");
        var request = new ReservationLetterDiscountRequest(" OF-2026-01 ", 20, " Programa educativo ", true);

        when(administrativeDocuments.requireOfficialLetter("missing")).thenThrow(
                new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNPROCESSABLE_CONTENT));
        assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> reservationService.authorizeLetterDiscount(
                reservation.getId(), new ReservationLetterDiscountRequest("missing", 20, "Motivo", true), reviewer.getId()));
        assertThat(reservation.getDiscountLetterNumber()).isNull();

        var discount = reservationService.authorizeLetterDiscount(reservation.getId(), request, reviewer.getId());
        reservationService.authorizeLetterDiscount(reservation.getId(), request, reviewer.getId());

        assertThat(discount.letterNumber()).isEqualTo("OF-2026-01");
        assertThat(reservation.getDiscountPercentage()).isEqualTo(20);
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.PENDING);
        verify(reservationHistoryRepository).save(argThat(history -> "LETTER_DISCOUNT_AUTHORIZED".equals(history.getAction())));
        verifyNoInteractions(notificationService);
    }

    @Test
    void assigningResponsiblePersistsReviewerAndWritesHistory() {
        var reviewer = new User("revisor@sizz.test", "Ana", "López", "hash", Role.ADMIN, Instant.now());
        reviewer.setActive(true);
        var reservation = new Reservation("RV-20261125-0001", timeSlot, RequesterType.SCHOOL,
                "Contacto", "contacto@sizz.test", null, null, 10, ReservationStatus.PENDING,
                null, null, true, reviewer, Instant.now(), Instant.now());
        when(reservationRepository.findByIdForUpdate(reservation.getId())).thenReturn(Optional.of(reservation));
        when(userRepository.findById(reviewer.getId())).thenReturn(Optional.of(reviewer));

        var result = reservationService.assignResponsible(reservation.getId(), reviewer.getId(), reviewer.getId());

        assertThat(result.responsibleUserId()).isEqualTo(reviewer.getId());
        assertThat(result.responsibleName()).isEqualTo("Ana López");
        assertThat(result.activityId()).isNull();
        assertThat(result.activityName()).isEqualTo("Entrada general");
        verify(reservationHistoryRepository).save(argThat(history -> "RESPONSIBLE_ASSIGNED".equals(history.getAction())));
    }

    @Test
    void createReservationRejectsConsentForAnEarlierNotice() {
        UUID currentVersion = UUID.randomUUID();
        when(administrativeDocuments.currentNotice()).thenReturn(
                Optional.of(new AdministrativeDocumentService.Notice(currentVersion)));
        var staleRequest = new ReservationRequest(timeSlot.getId(), "Ana", "ana@example.com", null,
                null, RequesterType.INDIVIDUAL, 1, null, true, null, null, null, UUID.randomUUID());

        var error = assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> reservationService.createReservation(staleRequest, UUID.randomUUID()));
        assertThat(error.getStatusCode().value()).isEqualTo(409);
        verify(timeSlotRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void createReservation_successful_locksSlotReservesCapacityAndSendsNotification() {
        UUID slotId = timeSlot.getId();
        UUID adultId = visitorTypeAdult.getId();
        UUID childId = visitorTypeChild.getId();

        when(timeSlotRepository.findByIdForUpdate(slotId)).thenReturn(Optional.of(timeSlot));
        when(visitorTypeRepository.findById(adultId)).thenReturn(Optional.of(visitorTypeAdult));
        when(visitorTypeRepository.findById(childId)).thenReturn(Optional.of(visitorTypeChild));
        when(reservationRepository.existsByFolio(anyString())).thenReturn(false);
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(i -> i.getArgument(0));
        when(reservationDetailRepository.save(any(ReservationDetail.class))).thenAnswer(i -> i.getArgument(0));

        UUID publishedNotice = UUID.randomUUID();
        when(administrativeDocuments.currentNotice()).thenReturn(
                Optional.of(new AdministrativeDocumentService.Notice(publishedNotice)));
        ReservationRequest request = new ReservationRequest(
                slotId,
                "Juan Pérez",
                "juan@correo.com",
                "4921234567",
                "Escuela Primaria López",
                RequesterType.SCHOOL,
                15,
                "Visita escolar",
                true,
                List.of(
                        new DetailRequest(adultId, 5),
                        new DetailRequest(childId, 10)
                ), null, null, publishedNotice
        );

        User actor = new User("juan@correo.com", "Juan", "Pérez", "hash", Role.USER, Instant.now());
        when(userRepository.findById(actor.getId())).thenReturn(Optional.of(actor));
        ReservationResponse response = reservationService.createReservation(request, actor.getId());

        assertThat(response).isNotNull();
        assertThat(response.folio()).startsWith("RV-");
        assertThat(response.contactName()).isEqualTo("Juan Pérez");
        assertThat(response.activityId()).isNull();
        assertThat(response.activityName()).isEqualTo("Entrada general");
        verify(formService).validateAnswers(null, null, null);
        assertThat(response.contactEmail()).isEqualTo("juan@correo.com");
        assertThat(response.visitorCount()).isEqualTo(15);
        assertThat(response.privacyNoticeVersion()).isEqualTo(publishedNotice.toString());
        assertThat(response.status()).isEqualTo(ReservationStatus.PENDING);
        assertThat(response.details()).hasSize(2);

        // Verify capacity in slot was reserved: 10 + 15 = 25
        assertThat(timeSlot.getReservedCount()).isEqualTo(25);
        verify(timeSlotRepository).save(timeSlot);
        verify(reservationHistoryRepository).save(any(ReservationHistory.class));
        verify(notificationService).sendRequestReceived(any(Reservation.class));
    }

    @Test
    void createReservation_insufficientCapacity_throwsConflictException() {
        UUID slotId = timeSlot.getId();
        when(timeSlotRepository.findByIdForUpdate(slotId)).thenReturn(Optional.of(timeSlot));

        // Available slots = 30 - 10 = 20. Requesting 25 must fail.
        ReservationRequest request = new ReservationRequest(
                slotId,
                "Maria Gómez",
                "maria@correo.com",
                "4929876543",
                null,
                RequesterType.INDIVIDUAL,
                25,
                null,
                true,
                null
        );

        assertThatThrownBy(() -> reservationService.createReservation(request, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Cupo insuficiente");

        verify(reservationRepository, never()).save(any());
        verify(notificationService, never()).sendRequestReceived(any());
    }

    @Test
    void createReservation_mismatchedDetailsSum_throwsBadRequestException() {
        UUID slotId = timeSlot.getId();
        UUID adultId = visitorTypeAdult.getId();

        when(timeSlotRepository.findByIdForUpdate(slotId)).thenReturn(Optional.of(timeSlot));

        ReservationRequest request = new ReservationRequest(
                slotId,
                "Maria Gómez",
                "maria@correo.com",
                null,
                null,
                RequesterType.INDIVIDUAL,
                10,
                null,
                true,
                List.of(new DetailRequest(adultId, 5)) // 5 != 10
        );

        assertThatThrownBy(() -> reservationService.createReservation(request, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("no coincide con el total");
    }

    @Test
    void createReservation_sameDaySlotThatAlreadyStarted_isRejected() {
        TimeSlot startedSlot = new TimeSlot(null, LocalTime.MIDNIGHT, LocalTime.of(1, 0), 30, 0,
                "AVAILABLE", Instant.now(), LocalDate.now());
        when(timeSlotRepository.findByIdForUpdate(startedSlot.getId())).thenReturn(Optional.of(startedSlot));
        ReservationRequest request = new ReservationRequest(startedSlot.getId(), "Ana", "ana@example.com", null,
                null, RequesterType.INDIVIDUAL, 1, null, true, null);

        assertThatThrownBy(() -> reservationService.createReservation(request, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("horario ya inició");
    }

    @Test
    void createReservation_rejectsDynamicAnswersPackedInsideNotes() {
        ReservationRequest request = new ReservationRequest(timeSlot.getId(), "Ana", "ana@example.com", null,
                null, RequesterType.INDIVIDUAL, 1, "__SIZZ_RESERVATION_FORM_V1__:{\"answers\":{}}", true, null);

        assertThatThrownBy(() -> reservationService.createReservation(request, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("formVersionId y answers");
        verify(timeSlotRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void updateReservation_requiresUpdatedBreakdownWhenVisitorCountChanges() {
        User actor = new User("juan@correo.com", "Juan", "Pérez", "hash", Role.USER, Instant.now());
        Reservation reservation = new Reservation("RV-20261125-0001", timeSlot, RequesterType.SCHOOL,
                "Juan Pérez", "juan@correo.com", null, null, 10, ReservationStatus.PENDING, null,
                null, true, actor, Instant.now(), Instant.now());
        ReservationDetail existingDetail = new ReservationDetail(reservation, visitorTypeAdult, 10);
        when(reservationRepository.findByIdForUpdate(reservation.getId())).thenReturn(Optional.of(reservation));
        when(userRepository.findById(actor.getId())).thenReturn(Optional.of(actor));
        when(reservationDetailRepository.findByReservation(reservation)).thenReturn(List.of(existingDetail));

        ReservationUpdateRequest request = new ReservationUpdateRequest(null, null, null, null,
                15, null, null, "Ajuste de visitantes");

        assertThatThrownBy(() -> reservationService.updateReservation(reservation.getId(), request, actor.getId()))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("nuevo desglose");
        verify(timeSlotRepository, never()).findByIdForUpdate(any());
    }

    @Test
    void updateStatus_toCancelled_releasesSlotCapacityAndSendsCancellation() {
        User actor = new User("admin@zigzag.com", "Admin", "SIZZ", "hash", Role.ADMIN, Instant.now());
        Reservation reservation = new Reservation(
                "RV-20261110-0001",
                timeSlot,
                RequesterType.INDIVIDUAL,
                "Juan Pérez",
                "juan@correo.com",
                null,
                null,
                10,
                ReservationStatus.CONFIRMED,
                null,
                null,
                true,
                actor,
                Instant.now(),
                Instant.now()
        );
        UUID resId = reservation.getId();

        when(reservationRepository.findByIdForUpdate(resId)).thenReturn(Optional.of(reservation));
        when(timeSlotRepository.findByIdForUpdate(timeSlot.getId())).thenReturn(Optional.of(timeSlot));
        when(userRepository.findById(actor.getId())).thenReturn(Optional.of(actor));
        when(reservationRepository.save(any(Reservation.class))).thenAnswer(i -> i.getArgument(0));

        // Initially timeSlot reservedCount was 10. Releasing 10 visitors should make it 0
        UpdateReservationStatusRequest request = new UpdateReservationStatusRequest(
                ReservationStatus.CANCELLED,
                "Imprevisto del grupo"
        );

        ReservationResponse response = reservationService.updateStatus(resId, request, actor.getId());

        assertThat(response.status()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(reservation.getCancelReason()).isEqualTo("Imprevisto del grupo");
        assertThat(timeSlot.getReservedCount()).isEqualTo(0);
        verify(timeSlotRepository).save(timeSlot);
        verify(notificationService).sendCancellation(reservation, "Imprevisto del grupo");
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.EnumSource(value = ReservationStatus.class, names = {"CONFIRMED", "CANCELLED"})
    void administrativeDecisionQueuesTheMatchingEmailOnce(ReservationStatus status) {
        var admin = new User("admin@sizz.test", "Ana", "López", "hash", Role.ADMIN, Instant.now());
        var reservation = new Reservation("RV-REVISION", timeSlot, RequesterType.GROUP,
                "Contacto", "contacto@sizz.test", null, null, 10, ReservationStatus.PENDING,
                null, null, true, admin, Instant.now(), Instant.now());
        when(reservationRepository.findByIdForUpdate(reservation.getId())).thenReturn(Optional.of(reservation));
        when(timeSlotRepository.findByIdForUpdate(timeSlot.getId())).thenReturn(Optional.of(timeSlot));
        when(userRepository.findById(admin.getId())).thenReturn(Optional.of(admin));
        when(reservationRepository.save(reservation)).thenReturn(reservation);
        var request = new UpdateReservationStatusRequest(status, "Decisión de prueba");

        reservationService.updateStatus(reservation.getId(), request, admin.getId());
        reservationService.updateStatus(reservation.getId(), request, admin.getId());

        if (status == ReservationStatus.CONFIRMED) {
            verify(notificationService).sendConfirmation(reservation);
        } else {
            verify(notificationService).sendRejection(reservation);
        }
        verifyNoMoreInteractions(notificationService);
    }

    @Test
    void updateStatus_reactivateCancelled_isRejectedAsTerminal() {
        Reservation reservation = new Reservation(
                "RV-20261110-0001",
                timeSlot,
                RequesterType.INDIVIDUAL,
                "Juan Pérez",
                "juan@correo.com",
                null,
                null,
                5,
                ReservationStatus.CANCELLED,
                "Cancelación previa",
                null,
                true,
                null,
                Instant.now(),
                Instant.now()
        );
        UUID resId = reservation.getId();

        when(reservationRepository.findByIdForUpdate(resId)).thenReturn(Optional.of(reservation));
        UpdateReservationStatusRequest request = new UpdateReservationStatusRequest(
                ReservationStatus.CONFIRMED,
                "Reactivación solicitada"
        );

        assertThatThrownBy(() -> reservationService.updateStatus(resId, request, null))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Transición de estado no permitida");
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CANCELLED);
        assertThat(timeSlot.getReservedCount()).isEqualTo(10);
        verify(timeSlotRepository, never()).save(any());
    }

    @Test
    void updateStatus_ownerCannotConfirmOwnReservation() {
        User owner = new User("owner@example.com", "Owner", "Test", "hash", Role.USER, Instant.now());
        Reservation reservation = new Reservation("RV-20261125-0001", timeSlot, RequesterType.INDIVIDUAL,
                "Owner Test", "owner@example.com", null, null, 1, ReservationStatus.PENDING, null,
                null, true, owner, Instant.now(), Instant.now());
        when(reservationRepository.findByIdForUpdate(reservation.getId())).thenReturn(Optional.of(reservation));
        when(userRepository.findById(owner.getId())).thenReturn(Optional.of(owner));

        assertThatThrownBy(() -> reservationService.updateStatus(reservation.getId(),
                new UpdateReservationStatusRequest(ReservationStatus.CONFIRMED, null), owner.getId()))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class)
                .hasMessageContaining("El rol no puede realizar esta transición");
        verify(timeSlotRepository, never()).findByIdForUpdate(any());
    }
}
