package com.zigzag.sizz.auth.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;

import com.zigzag.sizz.auth.exception.AccountNotVerifiedException;
import com.zigzag.sizz.auth.model.VerificationCode;
import com.zigzag.sizz.auth.repository.VerificationCodeRepository;
import java.util.List;
import com.zigzag.sizz.user.model.Role;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.zigzag.sizz.auth.dto.LoginRequest;
import com.zigzag.sizz.auth.dto.RefreshRequest;
import com.zigzag.sizz.auth.dto.RegisterRequest;
import com.zigzag.sizz.auth.dto.VerifyRequest;
import com.zigzag.sizz.auth.dto.TokenResponse;
import com.zigzag.sizz.auth.exception.EmailAlreadyExistsException;
import com.zigzag.sizz.auth.model.RefreshToken;
import com.zigzag.sizz.user.model.User;
import com.zigzag.sizz.auth.repository.RefreshTokenRepository;
import com.zigzag.sizz.user.repository.UserRepository;
import com.zigzag.sizz.security.JwtProperties;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Service
public class AuthService {

	private static final SecureRandom RANDOM = new SecureRandom();

	private final UserRepository users;
	private final RefreshTokenRepository refreshTokens;
	private final VerificationCodeRepository verificationCodes;
	private final PasswordEncoder passwordEncoder;
	private final JwtService jwtService;
	private final JwtProperties properties;
	private final String dummyPasswordHash;
	private final EmailService emailService;

	public AuthService(UserRepository users, RefreshTokenRepository refreshTokens,
					   VerificationCodeRepository verificationCodes, PasswordEncoder passwordEncoder,
					   JwtService jwtService, JwtProperties properties, EmailService emailService) {
		this.users = users;
		this.refreshTokens = refreshTokens;
		this.verificationCodes = verificationCodes;
		this.passwordEncoder = passwordEncoder;
		this.jwtService = jwtService;
		this.properties = properties;
		this.dummyPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
		this.emailService = emailService;
	}

	/**
	 * Registra al usuario con is_active=false y le envía el código de verificación.
	 * No devuelve tokens; el usuario debe verificar su correo para activar la cuenta.
	 */
	@Transactional
	public void register(RegisterRequest request) {
		var firstName = request.firstName().trim();
		var lastName  = request.lastName().trim();
		var email     = normalize(request.email());

		// Tarea 1: El registro público NO puede elegir roles privilegiados
		Role requestedRole = request.role() != null ? request.role() : Role.USER;
		if (requestedRole != Role.USER && requestedRole != Role.GUIDE) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
				"El registro público no puede solicitar roles administrativos");
		}

		// Tarea 3: Rechazar cualquier cuenta existente (activa o inactiva)
		// para no activar silenciosamente credenciales de un registro previo
		var existing = users.findByEmail(email).orElse(null);
		if (existing != null) {
			throw new EmailAlreadyExistsException();
		}

		User user;
		try {
			user = users.saveAndFlush(new User(
					email, firstName, lastName,
					passwordEncoder.encode(request.password()),
					requestedRole,
					Instant.now()
			));
		} catch (DataIntegrityViolationException e) {
			throw new EmailAlreadyExistsException();
		}

		issueAndSendCode(user);
	}

	/**
	 * Verifica el código OTP, activa la cuenta y devuelve los tokens de sesión.
	 * Tarea 1 (revisión): No reactivar cuentas desactivadas administrativamente.
	 * Tarea 2 (revisión): Bloqueo pesimista para serializar con desactivación administrativa.
	 */
	@Transactional
	public TokenResponse verifyAccount(VerifyRequest request) {
		var email = normalize(request.email());
		var user  = users.findByEmailForUpdate(email)
				.orElseThrow(() -> new IllegalArgumentException("No existe una cuenta con este correo."));

		if (user.isActive()) {
			throw new IllegalArgumentException("Esta cuenta ya está verificada. Inicia sesión directamente.");
		}

		// Tarea 1 (revisión): Si el flag is_admin_deactivated está activo,
		// la cuenta fue desactivada por un administrador y no puede reactivarse
		// mediante el flujo público de verificación.
		if (user.isAdminDeactivated()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
				"Esta cuenta fue desactivada administrativamente. Contacta al administrador.");
		}

		// Conservar bloqueo previo: si tiene códigos usados, ya se verificó antes
		// y fue desactivada; el flag puede estar false si V28 aún no lo inicializó.
		List<VerificationCode> usedCodes = verificationCodes.findByUserAndUsedTrue(user);
		if (!usedCodes.isEmpty()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN,
				"Esta cuenta fue desactivada administrativamente. Contacta al administrador.");
		}

		var codeHash  = hash(request.code().trim());
		var validCode = verificationCodes.findByUserAndCodeHash(user, codeHash)
				.filter(v -> v.isValid(Instant.now()))
				.orElseThrow(() -> new IllegalArgumentException("Código de verificación incorrecto o expirado."));

		validCode.markUsed();
		user.activate();

		return issueTokens(user);
	}

	/**
	 * Inicia sesión. Si las credenciales son correctas pero la cuenta no está activa,
	 * lanza AccountNotVerifiedException (el frontend redirigirá a verificación).
	 */
	@Transactional
	public TokenResponse login(LoginRequest request) {
		var user         = users.findByEmail(normalize(request.email())).orElse(null);
		var passwordHash = user == null ? dummyPasswordHash : user.getPasswordHash();

		if (!passwordEncoder.matches(request.password(), passwordHash) || user == null) {
			throw new BadCredentialsException("Invalid credentials");
		}

		if (!user.isActive()) {
			throw new AccountNotVerifiedException();
		}

		return issueTokens(user);
	}

	@Transactional
	public TokenResponse refresh(RefreshRequest request) {
		var now   = Instant.now();
		var token = refreshTokens.findByTokenHash(hash(request.refreshToken()))
				.filter(value -> value.isActive(now))
				.orElseThrow(() -> new BadCredentialsException("Invalid refresh token"));
		// Tarea 7: Rechazar refresh si la cuenta fue desactivada
		if (!token.getUser().isActive()) {
			throw new BadCredentialsException("Account is disabled");
		}
		token.revoke(now);
		return issueTokens(token.getUser());
	}

	/**
	 * Reenvía el código de verificación. Solo para cuentas inactivas existentes.
	 * Tarea 1 (revisión): No enviar código a cuentas desactivadas administrativamente.
	 * Usado desde la pantalla de verificación o tras un login con cuenta inactiva.
	 */
	@Transactional
	public void sendVerificationCode(String email, String firstName) {
		var normalizedEmail = normalize(email);
		var user = users.findByEmail(normalizedEmail).orElse(null);

		if (user == null) {
			// No revelar si el correo existe o no — respuesta silenciosa
			return;
		}
		if (user.isActive()) {
			throw new EmailAlreadyExistsException();
		}

		// Tarea 1 (revisión): Si el flag is_admin_deactivated está activo,
		// no enviar código — la cuenta fue desactivada por un administrador.
		if (user.isAdminDeactivated()) {
			// Silencioso para no revelar que la cuenta existe y está bloqueada
			return;
		}

		// Conservar bloqueo previo: si tiene códigos usados, ya se verificó antes
		// y fue desactivada; el flag puede estar false si V28 aún no lo inicializó.
		List<VerificationCode> usedCodes = verificationCodes.findByUserAndUsedTrue(user);
		if (!usedCodes.isEmpty()) {
			// Silencioso para no revelar que la cuenta existe y está bloqueada
			return;
		}

		issueAndSendCode(user);
	}

	// ── Helpers privados ──────────────────────────────────────────────────────

	private void issueAndSendCode(User user) {
		String code      = String.format("%06d", RANDOM.nextInt(1_000_000));
		Instant expiresAt = Instant.now().plus(Duration.ofMinutes(10));
		verificationCodes.save(new VerificationCode(user, hash(code), expiresAt));
		emailService.sendVerificationCode(user.getEmail(), user.getFirstName(), code);
	}

	private TokenResponse issueTokens(User user) {
		var now          = Instant.now();
		var refreshToken = randomToken();
		refreshTokens.save(new RefreshToken(user, hash(refreshToken), now.plus(properties.refreshTokenTtl()), now));
		return new TokenResponse(jwtService.createAccessToken(user, now), refreshToken, "Bearer",
				properties.accessTokenTtl().toSeconds());
	}

	private String normalize(String value) {
		return value.trim().toLowerCase(Locale.ROOT);
	}

	private String randomToken() {
		var bytes = new byte[32];
		RANDOM.nextBytes(bytes);
		return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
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
