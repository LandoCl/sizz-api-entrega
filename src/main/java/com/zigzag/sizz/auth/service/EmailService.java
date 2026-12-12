package com.zigzag.sizz.auth.service;

import java.net.URI;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

@Service
public class EmailService {

    private final JavaMailSender mailSender;
    private final String sender;
    private final String verificationUrl;

    public EmailService(
            JavaMailSender mailSender,
            @Value("${spring.mail.username}") String sender,
            @Value("${sizz.portal-url}") String portalUrl) {
        this.mailSender = mailSender;
        this.sender = sender;
        this.verificationUrl = URI.create(portalUrl).resolve("/register/verify-account").toString();
    }

    public void sendVerificationCode(String toEmail, String firstName, String code) {
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(sender);
            helper.setTo(toEmail);
            helper.setSubject("Confirma tu correo electrónico · Zigzag");
            helper.setText(buildHtml(firstName, code), true);
            mailSender.send(message);
        } catch (MessagingException e) {
            throw new RuntimeException("Error al enviar el correo de verificación", e);
        }
    }

    public void sendPasswordResetCode(String toEmail, String firstName, String code) {
        MimeMessage message = mailSender.createMimeMessage();
        try {
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(sender);
            helper.setTo(toEmail);
            helper.setSubject("Restablece tu contraseña · Zigzag");
            helper.setText(buildResetPasswordHtml(firstName, code), true);
            mailSender.send(message);
        } catch (MessagingException e) {
            throw new RuntimeException("Error al enviar el correo de recuperacion", e);
        }
    }

    private String buildResetPasswordHtml(String firstName, String code) {
        // Tarea 16: Escapar HTML para prevenir inyección
        String safeName = HtmlUtils.htmlEscape(firstName != null ? firstName : "Usuario");
        return """
                <!DOCTYPE html>
                <html lang="es">
                <head>
                  <meta charset="UTF-8" />
                  <title>Restablecer contraseña · Zigzag</title>
                </head>
                <body style="margin:0;padding:0;background-color:#EDF0F4;font-family:'Segoe UI',Arial,sans-serif;">
                  <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:#EDF0F4;padding:40px 16px 60px;">
                    <tr>
                      <td align="center">
                        <table width="600" cellpadding="0" cellspacing="0" style="max-width:600px;width:100%%;background-color:#ffffff;border-radius:16px;overflow:hidden;box-shadow:0 4px 24px rgba(0,0,0,0.08);">
                          <tr>
                            <td style="background-color:#0D2137;padding:32px 24px;text-align:center;">
                              <img src="https://zigzag.edu.mx/assets/logo_zigzag_main.png" alt="Zigzag" height="56" style="display:block;margin:0 auto 8px;" />
                              <p style="margin:0;color:#5BA4CF;font-size:11px;letter-spacing:0.03em;">Centro Interactivo de Ciencia y Tecnología · Zacatecas</p>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:36px 40px 32px;">
                              <p style="margin:0 0 4px;font-size:16px;font-weight:600;color:#1A2B3C;">Hola, %s</p>
                              <h1 style="margin:0 0 20px;font-size:24px;font-weight:700;color:#0D2137;">Restablecimiento de contraseña</h1>
                              <p style="margin:0 0 24px;font-size:14px;color:#6B7A8D;line-height:1.6;">
                                Recibimos una solicitud para restablecer la contraseña de tu cuenta en el Sistema Integral Zigzag. Usa el siguiente código para continuar:
                              </p>
                              <table width="100%%" cellpadding="0" cellspacing="0" style="margin-bottom:28px;">
                                <tr>
                                  <td style="background-color:#E8F2FB;border-radius:12px;padding:24px;text-align:center;">
                                    <p style="margin:0 0 8px;font-size:11px;font-weight:700;color:#1668BE;letter-spacing:0.1em;text-transform:uppercase;">Código de Recuperación</p>
                                    <p style="margin:0 0 8px;font-size:42px;font-weight:800;color:#0D2137;letter-spacing:0.12em;">%s</p>
                                    <p style="margin:0;font-size:13px;font-weight:600;color:#D44B21;">Válido durante 15 minutos</p>
                                  </td>
                                </tr>
                              </table>
                              <p style="margin:0;font-size:12px;color:#8A9BA8;line-height:1.5;">Si no solicitaste este cambio, puedes ignorar este correo de forma segura.</p>
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(safeName, code);
    }

    private String buildHtml(String firstName, String code) {
        // Tarea 16: Escapar HTML para prevenir inyección
        String safeName = HtmlUtils.htmlEscape(firstName != null ? firstName : "Usuario");
        return """
                <!DOCTYPE html>
                <html lang="es">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>Código de verificación · Zigzag</title>
                </head>
                <body style="margin:0;padding:0;background-color:#EDF0F4;font-family:'Segoe UI',Arial,sans-serif;">
                  <table width="100%%" cellpadding="0" cellspacing="0" style="background-color:#EDF0F4;padding:40px 16px 60px;">
                    <tr>
                      <td align="center">
                        <table width="600" cellpadding="0" cellspacing="0" style="max-width:600px;width:100%%;background-color:#ffffff;border-radius:16px;overflow:hidden;box-shadow:0 4px 24px rgba(0,0,0,0.08);">

                          <!-- HEADER -->
                          <tr>
                            <td style="background-color:#0D2137;padding:32px 24px;text-align:center;">
                              <img
                                src="https://zigzag.edu.mx/assets/logo_zigzag_main.png"
                                alt="Zigzag"
                                height="56"
                                style="display:block;margin:0 auto 8px;"
                              />
                              <p style="margin:0;color:#5BA4CF;font-size:11px;letter-spacing:0.03em;">
                                Centro Interactivo de Ciencia y Tecnología · Zacatecas
                              </p>
                            </td>
                          </tr>

                          <!-- BODY -->
                          <tr>
                            <td style="padding:36px 40px 32px;">

                              <p style="margin:0 0 4px;font-size:16px;font-weight:600;color:#1A2B3C;">
                                Hola, %s
                              </p>
                              <h1 style="margin:0 0 20px;font-size:26px;font-weight:700;color:#0D2137;line-height:1.2;">
                                Confirma tu correo electrónico
                              </h1>

                              <p style="margin:0 0 28px;font-size:14px;color:#6B7A8D;line-height:1.6;text-align:center;">
                                Gracias por crear una cuenta en el Sistema Integral Zigzag.<br/>
                                Usa el siguiente código para completar tu registro:
                              </p>

                              <!-- CODE BOX -->
                              <table width="100%%" cellpadding="0" cellspacing="0" style="margin-bottom:28px;">
                                <tr>
                                  <td style="background-color:#E8F2FB;border-radius:12px;padding:28px 24px 20px;text-align:center;">
                                    <p style="margin:0 0 12px;font-size:11px;font-weight:700;color:#1668BE;letter-spacing:0.1em;text-transform:uppercase;">
                                      Código de Verificación
                                    </p>
                                    <p style="margin:0 0 12px;font-size:48px;font-weight:800;color:#0D2137;letter-spacing:0.12em;line-height:1;">
                                      %s
                                    </p>
                                    <p style="margin:0;font-size:13px;font-weight:600;color:#D44B21;">
                                      Válido durante 10 minutos
                                    </p>
                                  </td>
                                </tr>
                              </table>

                              <!-- CTA BUTTON -->
                              <table width="100%%" cellpadding="0" cellspacing="0" style="margin-bottom:20px;">
                                <tr>
                                  <td align="center">
                                    <a
                                      href="%s"
                                      style="display:block;background-color:#1668BE;color:#ffffff;text-decoration:none;text-align:center;padding:16px 24px;border-radius:8px;font-size:15px;font-weight:700;letter-spacing:0.02em;"
                                    >
                                      Validar mi correo electrónico
                                    </a>
                                  </td>
                                </tr>
                              </table>

                              <!-- FALLBACK -->
                              <p style="margin:0 0 32px;font-size:13px;color:#6B7A8D;line-height:1.6;text-align:center;">
                                Si el botón no funciona, vuelve a la pantalla de registro e ingresa
                                manualmente el código <strong>%s</strong>.
                              </p>

                              <!-- DIVIDER -->
                              <hr style="border:none;border-top:1px solid #E2E8EF;margin:0 0 24px;" />

                              <!-- NO-REQUEST SECTION -->
                              <p style="margin:0 0 8px;font-size:15px;font-weight:700;color:#1A2B3C;">
                                ¿No solicitaste esta cuenta?
                              </p>
                              <p style="margin:0;font-size:13px;color:#6B7A8D;line-height:1.6;">
                                Puedes ignorar este correo. Nadie podrá activar la cuenta sin el código de verificación.
                              </p>

                            </td>
                          </tr>

                          <!-- FOOTER -->
                          <tr>
                            <td style="border-top:1px solid #E2E8EF;padding:20px 40px;text-align:center;">
                              <p style="margin:0;font-size:12px;color:#9AAABB;letter-spacing:0.02em;">
                                Centro Interactivo de Ciencia y Tecnología Zigzag · Zacatecas
                              </p>
                            </td>
                          </tr>

                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(safeName, code, HtmlUtils.htmlEscape(verificationUrl), code);
    }

    public void sendEventRegistration(String toEmail, String name, String eventTitle, String folio) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(toEmail);
        message.setSubject("Inscripción confirmada: " + eventTitle);
        message.setText("Hola " + name + ",\n\nTu inscripción al evento \"" + eventTitle
                + "\" quedó confirmada.\n\nTu folio es: " + folio
                + "\nPresenta este folio el día del evento.\n\nCentro Interactivo de Ciencia y Tecnología ZigZag");
        mailSender.send(message);
    }
}
