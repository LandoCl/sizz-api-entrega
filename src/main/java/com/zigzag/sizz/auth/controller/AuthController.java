package com.zigzag.sizz.auth.controller;

import com.zigzag.sizz.auth.dto.*;
import com.zigzag.sizz.auth.service.PasswordResetService;
import io.swagger.v3.oas.annotations.Operation;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.zigzag.sizz.auth.service.AuthService;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

	private final AuthService authService;
	private final PasswordResetService passwordResetService;

	public AuthController(AuthService authService,  PasswordResetService passwordResetService) {
		this.authService = authService;
		this.passwordResetService = passwordResetService;
	}

	/** Guarda el usuario inactivo y envía el código de verificación al correo. */
	@PostMapping("/register")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void register(@Valid @RequestBody RegisterRequest request) {
		authService.register(request);
	}

	/** Verifica el código OTP, activa la cuenta y devuelve los tokens de sesión. */
	@PostMapping("/verify")
	public TokenResponse verify(@Valid @RequestBody VerifyRequest request) {
		return authService.verifyAccount(request);
	}

	@PostMapping("/login")
	public TokenResponse login(@Valid @RequestBody LoginRequest request) {
		return authService.login(request);
	}

	@PostMapping("/refresh")
	public TokenResponse refresh(@Valid @RequestBody RefreshRequest request) {
		return authService.refresh(request);
	}

	@PostMapping("/send-verification-code")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void sendVerificationCode(@Valid @RequestBody SendCodeRequest request) {
		authService.sendVerificationCode(request.email(), request.firstName());
	}

	@PostMapping("/forgot-password")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@Operation(summary = "Solicitar el codigo de restablecimiento de contraseña via email")
	public void forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
		passwordResetService.requestPasswordReset(request);
	}

	@PostMapping("/reset-password")
	@ResponseStatus(HttpStatus.OK)
	@Operation(summary = "Restablecer contraseña usando código OTP de 6 dígitos")
	public void resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
		passwordResetService.resetPassword(request);
	}
}
