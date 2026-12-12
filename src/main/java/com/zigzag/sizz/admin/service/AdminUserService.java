package com.zigzag.sizz.admin.service;

import com.zigzag.sizz.admin.dto.CreateUserRequest;
import com.zigzag.sizz.admin.dto.UpdateAdminUserRequest;
import com.zigzag.sizz.auth.model.VerificationCode;
import com.zigzag.sizz.auth.repository.VerificationCodeRepository;
import com.zigzag.sizz.auth.service.EmailService;
import com.zigzag.sizz.user.dto.UserResponse;
import com.zigzag.sizz.user.model.Role;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.user.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
import java.util.UUID;

@Service
public class AdminUserService {
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final VerificationCodeRepository verificationCodeRepository;
    private final EmailService emailService;

    public AdminUserService(UserRepository userRepository, PasswordEncoder passwordEncoder, VerificationCodeRepository verificationCodeRepository, EmailService emailService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.verificationCodeRepository = verificationCodeRepository;
        this.emailService = emailService;
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> listUsers(Pageable pageable) {
        return userRepository.findAll(pageable).map(UserResponse::fromEntity);
    }

    @Transactional
    public UserResponse createUser(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email)) {
            throw new IllegalArgumentException("Ya existe un usuario con este correo electrónico");
        }
        boolean active = request.shouldBeActive();
        User user = new User(
                email,
                request.firstName().trim(),
                request.lastName().trim(),
                passwordEncoder.encode(request.password()),
                request.role(),
                Instant.now()
        );
        user.setActive(active);
        User savedUser = userRepository.save(user);
        // Enviar código si se solicita o si el usuario debe verificar su cuenta
        if (request.shouldSendEmail() || !active) {
            String code = String.format("%06d", RANDOM.nextInt(1_000_000));
            Instant expiresAt = Instant.now().plus(Duration.ofHours(24));
            verificationCodeRepository.save(new VerificationCode(savedUser, hash(code), expiresAt));
            emailService.sendVerificationCode(savedUser.getEmail(), savedUser.getFirstName(), code);
        }
        return UserResponse.fromEntity(savedUser);
    }

    @Transactional(readOnly = true)
    public UserResponse getUserById(UUID id) {
        return userRepository.findById(id)
                .map(UserResponse::fromEntity)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
    }

    @Transactional
    public UserResponse updateUser(UUID id, UpdateAdminUserRequest request) {
        // Tarea 2 (revisión): Bloqueo pesimista para serializar con verificación concurrente.
        User user = userRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));

        if (request.firstName() != null && !request.firstName().isBlank()) {
            user.setFirstName(request.firstName().trim());
        }
        if (request.lastName() != null && !request.lastName().isBlank()) {
            user.setLastName(request.lastName().trim());
        }
        if (request.email() != null && !request.email().isBlank()) {
            String newEmail = request.email().trim().toLowerCase(Locale.ROOT);
            if (!newEmail.equals(user.getEmail()) && userRepository.existsByEmail(newEmail)) {
                throw new IllegalArgumentException("Ya existe otro usuario con este correo electrónico");
            }
            user.setEmail(newEmail);
        }
        if (request.role() != null) {
            user.setRole(request.role());
        }
        if (request.isActive() != null) {
            user.setActive(request.isActive());
            // Tarea 1 (revisión): Si un administrador desactiva la cuenta, marcar el flag explícito.
            // Si la reactiva, limpiar el flag.
            if (!request.isActive()) {
                user.setAdminDeactivated(true);
            } else {
                user.setAdminDeactivated(false);
            }
        }

        return UserResponse.fromEntity(user);
    }

    @Transactional
    public UserResponse updateRole(UUID id, Role role) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Usuario no encontrado"));
        user.setRole(role);
        return UserResponse.fromEntity(user);
    }
    private String hash(String token) {
        try {
            var digest = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
