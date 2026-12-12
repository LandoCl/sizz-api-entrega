package com.zigzag.sizz.auth.service;

import jakarta.mail.Multipart;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.javamail.JavaMailSender;

import java.io.ByteArrayOutputStream;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    private EmailService emailService;

    @BeforeEach
    void setUp() {
        emailService = new EmailService(mailSender, "sender@example.com", "https://sizz-entrega.example");
    }

    @Test
    void sendVerificationCodeSendsMimeMessageWithFormattedHtml() throws Exception {
        MimeMessage mimeMessage = new MimeMessage(Session.getInstance(new Properties()));
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        emailService.sendVerificationCode("user@example.com", "Juan", "123456");

        ArgumentCaptor<MimeMessage> captor = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mailSender).send(captor.capture());

        MimeMessage sentMessage = captor.getValue();
        assertThat(sentMessage.getAllRecipients()[0].toString()).isEqualTo("user@example.com");
        assertThat(sentMessage.getFrom()[0].toString()).isEqualTo("sender@example.com");
        assertThat(sentMessage.getSubject()).isEqualTo("Confirma tu correo electrónico · Zigzag");

        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        sentMessage.writeTo(outputStream);
        String rawContent = outputStream.toString();

        assertThat(rawContent).contains("Hola, Juan");
        assertThat(rawContent).contains("123456");
        assertThat(rawContent).contains("Validar mi correo");
        Multipart mixed = (Multipart) sentMessage.getContent();
        Multipart related = (Multipart) mixed.getBodyPart(0).getContent();
        assertThat(related.getBodyPart(0).getContent().toString())
                .contains("https://sizz-entrega.example/register/verify-account");
    }
}
