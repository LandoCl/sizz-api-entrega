package com.zigzag.sizz.reservations.service;

import com.zigzag.sizz.reservations.model.Reservation;
import org.springframework.core.io.ClassPathResource;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class ReservationDecisionEmail {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d 'de' MMMM 'de' uuuu",
            Locale.forLanguageTag("es-MX"));
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final String TEMPLATE = loadTemplate();

    private ReservationDecisionEmail() {}

    static String render(Reservation reservation, boolean accepted, String portalUrl) {
        String portal = HtmlUtils.htmlEscape(portalUrl.replaceAll("/+$", ""));
        var slot = reservation.getTimeSlot();
        String date = slot == null ? "—" : slot.getSlotDate().format(DATE);
        String time = slot == null ? "—" : slot.getStartTime().format(TIME) + " a " + slot.getEndTime().format(TIME);
        String greeting = "Hola, " + safe(reservation.getContactName(), "visitante") + ". ";
        String folio = safe(reservation.getFolio(), "—");

        if (accepted) {
            String details = section("Datos de tu visita",
                    row("Institución / grupo", safe(reservation.getInstitution(), "—"))
                    + row("Fecha", date) + row("Horario", time)
                    + row("Visitantes", reservation.getVisitorCount() + " personas"));
            details += callout("#fff5d6", "#8b6400", "#775d18", "border:1px solid #fff5d6", "Importante",
                    "Presenta este folio en taquilla para completar el pago y recibir tus accesos.");
            return TEMPLATE.formatted("#e8f6e6", "#239721", "ACEPTADA", "¡Tu reservación fue aceptada!",
                    greeting + "Tu visita al Zigzag quedó confirmada.", "✓", "#174c28", "Reservación confirmada",
                    "#357044", folio, details, portal + "/cuenta/reservaciones/" + reservation.getId(), "Ver mi reservación",
                    "¿Necesitas hacer un cambio?",
                    "Ingresa a tu cuenta para consultar el estado o contacta al equipo de reservaciones.", portal);
        }

        String details = """
                <h2 style="margin:30px 0 20px;font-size:17px">Motivo</h2>
                """ + callout("#f5f8fa", "#10243a", "#607086", "border:1px solid #d8e3ec;padding-bottom:36px", safe(reservation.getCancelReason(), "Consulta con el equipo de reservaciones."),
                "Puedes elegir otra fecha dentro de los horarios de atención.")
                + section("Solicitud original", row("Fecha solicitada", date) + row("Horario", time));
        return TEMPLATE.formatted("#fcebed", "#ef4050", "NO APROBADA", "No pudimos aprobar tu reservación",
                greeting + "Revisamos tu solicitud y por ahora no es posible confirmarla.", "×", "#7c2530",
                "Solicitud no aprobada", "#9b4550", folio, details, portal + "/cuenta/nueva-reservacion",
                "Solicitar otra fecha", "¿Tienes dudas?",
                "Consulta el <a href=\"" + portal + "/ayuda\" style=\"color:#0868b7\">centro de ayuda</a> para contactar al equipo.", portal);
    }

    private static String section(String title, String rows) {
        return """
                <h2 style="margin:30px 0 0;padding-bottom:12px;border-bottom:1px solid #d8e3ec;font-size:17px">%s</h2>
                <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="margin-top:10px">%s</table>
                """.formatted(title, rows);
    }

    private static String row(String label, String value) {
        return """
                <tr><td style="padding:12px 12px 12px 0;color:#708096;font-size:11px;font-weight:bold">%s</td>
                  <td align="right" style="padding:12px 0;font-size:13px;font-weight:bold;overflow-wrap:anywhere">%s</td></tr>
                """.formatted(label, value);
    }

    private static String callout(String background, String color, String descriptionColor, String extraStyle,
                                  String title, String description) {
        return """
                <div style="margin-top:22px;border-radius:10px;background:%s;padding:16px 24px;color:%s;overflow-wrap:anywhere;%s">
                  <strong style="font-size:13px">%s</strong>
                  <p style="margin:10px 0 0;font-size:12px;line-height:1.5;color:%s">%s</p>
                </div>
                """.formatted(background, color, extraStyle, title, descriptionColor, description);
    }

    private static String safe(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : HtmlUtils.htmlEscape(value);
    }

    private static String loadTemplate() {
        try (var input = new ClassPathResource("mail/reservation-decision.html").getInputStream()) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new UncheckedIOException("No se pudo cargar la plantilla de reservaciones", exception);
        }
    }
}
