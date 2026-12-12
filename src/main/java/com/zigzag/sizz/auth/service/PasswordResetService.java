package com.zigzag.sizz.auth.service;

import com.zigzag.sizz.auth.dto.ForgotPasswordRequest;
import com.zigzag.sizz.auth.dto.ResetPasswordRequest;
import com.zigzag.sizz.auth.model.PasswordResetToken;
import com.zigzag.sizz.auth.repository.PasswordResetTokenRepository;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class PasswordResetService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;

    public PasswordResetService(UserRepository userRepository,
                                PasswordResetTokenRepository tokenRepository,
                                PasswordEncoder passwordEncoder,
                                EmailService emailService) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
    }

    @Transactional
    public void requestPasswordReset(ForgotPasswordRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail).orElse(null);

        // Respuesta silenciosa para prevenir enumeración de correos
        if (user == null) {
            return;
        }

        // Tarea 15: Bloquear el usuario para serializar emisión y consumo de tokens
        User lockedUser = userRepository.findByIdForUpdate(user.getId()).orElse(null);
        if (lockedUser == null) {
            return;
        }

        // Invalidar tokens previos pendientes (después del bloqueo)
        var pendingTokens = tokenRepository.findByUserAndUsedFalse(lockedUser);
        for (var token : pendingTokens) {
            token.markUsed();
        }
        tokenRepository.saveAll(pendingTokens);

        // Generar nuevo código OTP de 6 dígitos
        String code = String.format("%06d", RANDOM.nextInt(1_000_000));
        Instant expiresAt = Instant.now().plus(Duration.ofMinutes(15));

        PasswordResetToken token = new PasswordResetToken(lockedUser, hash(code), expiresAt);
        tokenRepository.save(token);

        emailService.sendPasswordResetCode(lockedUser.getEmail(), lockedUser.getFirstName(), code);
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase(Locale.ROOT);
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new IllegalArgumentException("No se encontró una cuenta asociada a este correo"));

        // Tarea 15: Bloquear el usuario para serializar el consumo del token
        User lockedUser = userRepository.findByIdForUpdate(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("No se encontró una cuenta asociada a este correo"));

        String codeHash = hash(request.code().trim());
        PasswordResetToken token = tokenRepository
                .findTopByUserAndCodeHashAndUsedFalseOrderByCreatedAtDesc(lockedUser, codeHash)
                .orElseThrow(() -> new IllegalArgumentException("El código de verificación es inválido o ya ha expirado"));

        if (!token.isValid(Instant.now())) {
            throw new IllegalArgumentException("El código de verificación ha expirado o ya fue utilizado");
        }

        token.markUsed();
        tokenRepository.save(token);

        // Tarea 6: No reactivar la cuenta al cambiar la contraseña.
        // Si la cuenta fue desactivada administrativamente, se mantiene desactivada.
        lockedUser.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(lockedUser);
    }

    private String hash(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}