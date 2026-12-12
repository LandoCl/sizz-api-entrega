package com.zigzag.sizz.reservations.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Optional;
import java.util.Properties;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.mail.javamail.JavaMailSender;

import com.zigzag.sizz.catalog.model.Activity;
import com.zigzag.sizz.reservations.model.Reservation;
import com.zigzag.sizz.reservations.model.ReservationNotification;
import com.zigzag.sizz.reservations.model.ReservationStatus;
import com.zigzag.sizz.reservations.model.RequesterType;
import com.zigzag.sizz.reservations.model.TimeSlot;
import com.zigzag.sizz.reservations.repository.ReservationNotificationRepository;

class ReservationNotificationServiceTest {
    private final ReservationNotificationRepository notifications = mock(ReservationNotificationRepository.class);
    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final ReservationNotificationService service = new ReservationNotificationService(
            notifications, mailSender, mock(ApplicationEventPublisher.class));

    @Test
    void notificationCreatedBeforeRecipientColumnCanBeDeliveredToReservationContact() throws Exception {
        Reservation reservation = reservation("contact@example.test");
        ReservationNotification notification = new ReservationNotification(reservation, "CONFIRMACION", "EMAIL",
                "FAILED", 1, null, Instant.now().minusSeconds(1));
        when(notifications.findByIdForUpdate(notification.getId())).thenReturn(Optional.of(notification));
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));

        service.deliver(notification.getId());

        ArgumentCaptor<MimeMessage> message = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(message.capture());
        assertNotNull(message.getValue().getAllRecipients());
        assertEquals("contact@example.test", message.getValue().getAllRecipients()[0].toString());
        assertEquals("SENT", notification.getSendStatus());
        assertEquals(2, notification.getAttempts());
    }

    @Test
    void notificationWithCapturedRecipientContinuesUsingThatRecipient() throws Exception {
        Reservation reservation = reservation("current@example.test");
        ReservationNotification notification = new ReservationNotification(reservation, "CONFIRMACION", "EMAIL",
                "captured@example.test", Instant.now().minusSeconds(1));
        when(notifications.findByIdForUpdate(notification.getId())).thenReturn(Optional.of(notification));
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));

        service.deliver(notification.getId());

        ArgumentCaptor<MimeMessage> message = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(message.capture());
        assertEquals("captured@example.test", message.getValue().getAllRecipients()[0].toString());
    }

    @Test
    void rejectionIncludesTheEscapedReasonAndANewReservationLink() throws Exception {
        Reservation reservation = reservation("contact@example.test");
        reservation.setCancelReason("<Sin cupo>");
        ReservationNotification notification = new ReservationNotification(reservation, "RECHAZO", "EMAIL",
                "contact@example.test", Instant.now().minusSeconds(1));
        when(notifications.findByIdForUpdate(notification.getId())).thenReturn(Optional.of(notification));
        when(mailSender.createMimeMessage()).thenReturn(new MimeMessage(Session.getInstance(new Properties())));

        service.deliver(notification.getId());

        ArgumentCaptor<MimeMessage> message = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(message.capture());
        var mixed = (jakarta.mail.Multipart) message.getValue().getContent();
        var related = (jakarta.mail.Multipart) mixed.getBodyPart(0).getContent();
        String html = (String) related.getBodyPart(0).getContent();
        assertTrue(html.contains("&lt;Sin cupo&gt;"));
        assertTrue(html.contains("/cuenta/nueva-reservacion"));
        assertEquals("<reservation-logo>", related.getBodyPart(1).getHeader("Content-ID")[0]);
        assertTrue(message.getValue().getSubject().startsWith("Reservación no aprobada"));
        assertEquals("SENT", notification.getSendStatus());
    }

    @Test
    void missingPersistedAndReservationEmailStillFailsDelivery() {
        Reservation reservation = reservation(null);
        ReservationNotification notification = new ReservationNotification(reservation, "CONFIRMACION", "EMAIL",
                "FAILED", 1, null, Instant.now().minusSeconds(1));
        when(notifications.findByIdForUpdate(notification.getId())).thenReturn(Optional.of(notification));

        service.deliver(notification.getId());

        assertEquals("FAILED", notification.getSendStatus());
        assertEquals(2, notification.getAttempts());
    }

    private Reservation reservation(String email) {
        Activity activity = new Activity("Actividad", "Descripción", 60, true, Instant.now(), Instant.now(), "CIENCIA", 5, 80);
        TimeSlot slot = new TimeSlot(activity, LocalTime.of(9, 0), LocalTime.of(10, 0), 20, 0,
                "AVAILABLE", Instant.now(), LocalDate.now().plusDays(1));
        return new Reservation("RV-LEGACY", slot, RequesterType.GROUP, "Contacto", email, null, null, 10,
                ReservationStatus.PENDING, null, null, true, null, Instant.now(), Instant.now());
    }
}