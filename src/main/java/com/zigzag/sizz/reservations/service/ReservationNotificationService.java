package com.zigzag.sizz.reservations.service;

import com.zigzag.sizz.reservations.model.Reservation;
import com.zigzag.sizz.reservations.model.ReservationNotification;
import com.zigzag.sizz.reservations.repository.ReservationNotificationRepository;
import com.zigzag.sizz.reservations.dto.ReservationNotificationResponse;
import com.zigzag.sizz.reservations.dto.ReservationAdminNotificationResponse;
import org.springframework.context.ApplicationEventPublisher;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.HtmlUtils;

import java.time.Instant;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class ReservationNotificationService {

    private static final Logger log = LoggerFactory.getLogger(ReservationNotificationService.class);

    private final ReservationNotificationRepository notificationRepository;
    private final JavaMailSender mailSender;
    private final ApplicationEventPublisher events;

    @Value("${spring.mail.username:}")
    private String sender;

    @Value("${reservation.notifications.portal-url:https://sizz.zigzag.edu.mx}")
    private String portalUrl = "https://sizz.zigzag.edu.mx";

    public ReservationNotificationService(ReservationNotificationRepository notificationRepository,
                                          @Autowired(required = false) JavaMailSender mailSender,
                                          ApplicationEventPublisher events) {
        this.notificationRepository = notificationRepository;
        this.mailSender = mailSender;
        this.events = events;
    }

    // La notificación se registra en la transacción de la reservación y se despacha después del commit.
    @Transactional
    public void sendConfirmation(Reservation reservation) {
        queue(reservation, "CONFIRMACION");
    }

    @Transactional
    public void sendRejection(Reservation reservation) {
        queue(reservation, "RECHAZO");
    }

    @Transactional
    public void sendRequestReceived(Reservation reservation) {
        queue(reservation, "SOLICITUD_RECIBIDA");
    }

    @Transactional
    public void sendCancellation(Reservation reservation, String reason) {
        if (reason != null && !reason.isBlank()) reservation.setCancelReason(reason.trim());
        queue(reservation, "CANCELACION");
    }

    @Transactional(readOnly = true)
    public List<ReservationNotification> getPendingNotifications() {
        return notificationRepository.findBySendStatus("PENDING");
    }

    @Transactional(readOnly = true)
    public List<ReservationNotificationResponse> getForReservation(UUID reservationId) {
        return notificationRepository.findByReservationIdOrderByCreatedAtDesc(reservationId).stream()
                .map(ReservationNotificationResponse::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public List<ReservationAdminNotificationResponse> getAdminForReservation(UUID reservationId) {
        return notificationRepository.findByReservationIdOrderByCreatedAtDesc(reservationId).stream()
                .map(ReservationAdminNotificationResponse::fromEntity).toList();
    }

    @Transactional
    public ReservationNotificationResponse retry(UUID id) {
        ReservationNotification notification = notificationRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                        org.springframework.http.HttpStatus.NOT_FOUND, "Notificación no encontrada"));
        if (!"FAILED".equals(notification.getSendStatus())) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "Sólo se pueden reintentar notificaciones fallidas");
        }
        if (notification.getAttempts() >= 5) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.CONFLICT, "La notificación alcanzó el máximo de intentos");
        }
        notification.retryNow();
        notificationRepository.save(notification);
        events.publishEvent(new ReservationNotificationQueued(notification.getId()));
        return ReservationNotificationResponse.fromEntity(notification);
    }

    @Transactional
    public void deliver(UUID id) {
        ReservationNotification notification = notificationRepository.findByIdForUpdate(id).orElse(null);
        if (notification == null || "SENT".equals(notification.getSendStatus()) || notification.getAttempts() >= 5) return;
        if (notification.getAvailableAt().isAfter(Instant.now())) return;
        Instant attemptedAt = Instant.now();
        String failure = null;
        try {
            Reservation reservation = notification.getReservation();
            String recipient = notification.getRecipient();
            if (recipient == null || recipient.isBlank()) {
                recipient = reservation.getContactEmail();
            }
            if (mailSender == null || recipient == null || recipient.isBlank()) {
                throw new IllegalStateException("No hay un remitente o destinatario de correo configurado");
            }
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(recipient);
            if (sender != null && !sender.isBlank()) helper.setFrom(sender);
            if ("CANCELACION".equals(notification.getType())) {
                helper.setSubject("Cancelación de reservación " + reservation.getFolio() + " · Zigzag");
                helper.setText(buildCancellationHtml(reservation, reservation.getCancelReason()), true);
            } else if ("SOLICITUD_RECIBIDA".equals(notification.getType())) {
                helper.setSubject("Solicitud de reservación recibida " + reservation.getFolio() + " · Zigzag");
                helper.setText(buildRequestReceivedHtml(reservation), true);
            } else {
                boolean accepted = !"RECHAZO".equals(notification.getType());
                helper.setSubject((accepted ? "Reservación aceptada " : "Reservación no aprobada ")
                        + reservation.getFolio() + " · Zigzag");
                helper.setText(ReservationDecisionEmail.render(reservation, accepted, portalUrl), true);
                helper.addInline("reservation-logo", new ClassPathResource("mail/reservation-logo.png"), "image/png");
            }
            mailSender.send(message);
            notification.markSent(attemptedAt);
        } catch (Exception exception) {
            failure = exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage();
            long[] delays = {60, 300, 900, 3600, 3600};
            long delay = delays[Math.min(notification.getAttempts(), delays.length - 1)];
            notification.markFailed(failure, attemptedAt, attemptedAt.plus(Duration.ofSeconds(delay)));
            log.warn("No fue posible enviar notificación {}: {}", id, failure);
        }
        notificationRepository.save(notification);
    }

    @Transactional(readOnly = true)
    public List<UUID> findReadyForRetry() {
        return notificationRepository.findReadyForRetry(Set.of("PENDING", "FAILED"), Instant.now(),
                org.springframework.data.domain.PageRequest.of(0, 100));
    }

    private void queue(Reservation reservation, String type) {
        ReservationNotification notification = notificationRepository.save(new ReservationNotification(
                reservation, type, "EMAIL", reservation.getContactEmail(), Instant.now()));
        events.publishEvent(new ReservationNotificationQueued(notification.getId()));
    }

    private String buildRequestReceivedHtml(Reservation r) {
        String safeName = HtmlUtils.htmlEscape(r.getContactName() != null ? r.getContactName() : "Usuario");
        String safeActivity = HtmlUtils.htmlEscape(r.getActivity() != null
                ? r.getActivity().getName() : "Entrada general");
        return """
                <!DOCTYPE html>
                <html lang="es"><head><meta charset="UTF-8"/></head>
                <body style="font-family: Arial, sans-serif; background-color: #f4f6f9; padding: 20px;">
                  <div style="max-width: 600px; margin: 0 auto; background: #ffffff; border-radius: 8px; padding: 30px;">
                    <h2 style="color: #0D2137;">Solicitud recibida</h2>
                    <p>Hola <strong>%s</strong>, recibimos tu solicitud de reservación para <strong>%s</strong>.</p>
                    <p>Folio: <strong>%s</strong>. La solicitud está pendiente de revisión; este mensaje no confirma la visita.</p>
                  </div>
                </body></html>
                """.formatted(safeName, safeActivity, r.getFolio());
    }

    private String buildCancellationHtml(Reservation r, String reason) {
        // Tarea 16: Escapar HTML para prevenir inyección
        String safeName = HtmlUtils.htmlEscape(r.getContactName() != null ? r.getContactName() : "Usuario");
        String safeReason = reason != null && !reason.isBlank()
                ? "<p><strong>Motivo:</strong> " + HtmlUtils.htmlEscape(reason) + "</p>"
                : "";
        return """
                <!DOCTYPE html>
                <html lang="es">
                <head><meta charset="UTF-8"/></head>
                <body style="font-family: Arial, sans-serif; background-color: #f4f6f9; padding: 20px;">
                  <div style="max-width: 600px; margin: 0 auto; background: #ffffff; border-radius: 8px; padding: 30px;">
                    <h2 style="color: #c92a2a;">Reservación Cancelada</h2>
                    <p>Hola <strong>%s</strong>,</p>
                    <p>Te informamos que tu reservación con folio <strong>%s</strong> ha sido cancelada.</p>
                    %s
                    <p style="color: #6b7a8d; font-size: 13px; margin-top: 20px;">Si consideras que esto es un error, por favor contáctanos.</p>
                  </div>
                </body>
                </html>
                """.formatted(safeName, r.getFolio(), safeReason);
    }
}
