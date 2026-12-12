package com.zigzag.sizz.admin.service;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import com.zigzag.sizz.common.UuidV7;
import com.zigzag.sizz.user.model.Role;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "sizz.bootstrap-admin.enabled", havingValue = "true")
public class InitialAdmin implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(InitialAdmin.class);

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String password;

    public InitialAdmin(
            JdbcTemplate jdbc,
            PasswordEncoder passwordEncoder,
            @Value("${sizz.bootstrap-admin.email}") String email,
            @Value("${sizz.bootstrap-admin.password}") String password) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.email = email.strip().toLowerCase(Locale.ROOT);
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        validateEmail();
        if (password.isBlank() || password.length() < 16
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException(
                    "Configura SIZZ_BOOTSTRAP_ADMIN_PASSWORD con al menos 16 caracteres y como máximo 72 bytes.");
        }

        int inserted = jdbc.update("""
                INSERT INTO app_user (id, email, first_name, last_name, password_hash, created_at, role,
                                      is_active, is_admin_deactivated)
                VALUES (?, ?, 'Administrador', 'SIZZ', ?, CURRENT_TIMESTAMP, ?, TRUE, FALSE)
                ON CONFLICT DO NOTHING
                """, UuidV7.generate(), email, passwordEncoder.encode(password), Role.ADMIN.name());

        if (inserted == 1) {
            log.info("Cuenta de administración inicial creada.");
        } else {
            log.info("La cuenta de administración inicial ya estaba registrada. Se conservó su estado.");
        }
    }

    private void validateEmail() {
        try {
            InternetAddress address = new InternetAddress(email, true);
            if (email.length() > 320 || !email.equals(address.getAddress())) {
                throw new AddressException();
            }
        } catch (AddressException e) {
            throw new IllegalStateException("Configura un correo válido en SIZZ_BOOTSTRAP_ADMIN_EMAIL.");
        }
    }
}
