package com.zigzag.sizz.auth.exception;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ApiExceptionHandler {
	private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

	@ExceptionHandler(EmailAlreadyExistsException.class)
	ResponseEntity<ApiErrorResponse> emailConflict() {
		return error(HttpStatus.CONFLICT, "EMAIL_ALREADY_REGISTERED", "Este correo ya tiene una cuenta.");
	}

	@ExceptionHandler(AccountNotVerifiedException.class)
	ResponseEntity<ApiErrorResponse> accountNotVerified() {
		return error(HttpStatus.FORBIDDEN, "ACCOUNT_NOT_VERIFIED",
				"Debes verificar tu correo antes de iniciar sesión.");
	}

	@ExceptionHandler(BadCredentialsException.class)
	ResponseEntity<ApiErrorResponse> invalidCredentials() {
		return error(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "El correo o la contraseña son incorrectos.");
	}

	@ExceptionHandler(AccessDeniedException.class)
	ResponseEntity<ApiErrorResponse> accessDenied() {
		return error(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "No tienes permiso para realizar esta acción.");
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	ResponseEntity<ApiErrorResponse> invalidRequest(MethodArgumentNotValidException exception) {
		var details = exception.getBindingResult().getFieldErrors().stream()
				.map(field -> new ApiErrorResponse.FieldError(field.getField(), validationMessage(field.getDefaultMessage())))
				.toList();
		return error(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Revisa los campos indicados.", details);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	ResponseEntity<ApiErrorResponse> malformedBody() {
		return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST_BODY", "El cuerpo de la solicitud no es válido. Revisa el JSON y los tipos de datos.");
	}

	@ExceptionHandler(MissingServletRequestParameterException.class)
	ResponseEntity<ApiErrorResponse> missingParameter(MissingServletRequestParameterException exception) {
		return error(HttpStatus.BAD_REQUEST, "MISSING_PARAMETER", "Falta un parámetro requerido.",
				List.of(new ApiErrorResponse.FieldError(exception.getParameterName(), "Es obligatorio.")));
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	ResponseEntity<ApiErrorResponse> invalidParameter(MethodArgumentTypeMismatchException exception) {
		return error(HttpStatus.BAD_REQUEST, "INVALID_PARAMETER", "Un parámetro tiene un formato incorrecto.",
				List.of(new ApiErrorResponse.FieldError(exception.getName(), "Revisa el valor enviado.")));
	}

	@ExceptionHandler(HttpRequestMethodNotSupportedException.class)
	ResponseEntity<ApiErrorResponse> methodNotAllowed() {
		return error(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", "Este método HTTP no está disponible para la ruta solicitada.");
	}

	@ExceptionHandler(MaxUploadSizeExceededException.class)
	ResponseEntity<ApiErrorResponse> uploadTooLarge() {
		return error(HttpStatus.PAYLOAD_TOO_LARGE, "FILE_TOO_LARGE", "Un archivo o el total de la solicitud supera el tamaño permitido.");
	}

	@ExceptionHandler(NoResourceFoundException.class)
	ResponseEntity<ApiErrorResponse> resourceNotFound() {
		return error(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "La ruta solicitada no existe.");
	}

	@ExceptionHandler(ResponseStatusException.class)
	ResponseEntity<ApiErrorResponse> requestRejected(ResponseStatusException exception) {
		var status = HttpStatus.valueOf(exception.getStatusCode().value());
		var code = switch (status) {
			case BAD_REQUEST -> "INVALID_REQUEST";
			case NOT_FOUND -> "RESOURCE_NOT_FOUND";
			case CONFLICT -> "RESOURCE_CONFLICT";
		default -> "REQUEST_REJECTED";
		};
		var message = exception.getReason() == null ? "No fue posible procesar la solicitud." : exception.getReason();
		return error(status, code, message);
	}

	@ExceptionHandler(IllegalArgumentException.class)
	ResponseEntity<ApiErrorResponse> invalidArgument(IllegalArgumentException exception) {
		return error(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", exception.getMessage());
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	ResponseEntity<ApiErrorResponse> dataConflict() {
		return error(HttpStatus.CONFLICT, "DATA_CONFLICT", "La operación entra en conflicto con información existente.");
	}

	@ExceptionHandler(Exception.class)
	ResponseEntity<ApiErrorResponse> unexpected(Exception exception) {
		log.error("Error no controlado al procesar la solicitud", exception);
		return error(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Ocurrió un error interno. Intenta de nuevo más tarde.");
	}

	private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String code, String message) {
		return error(status, code, message, List.of());
	}

	private ResponseEntity<ApiErrorResponse> error(HttpStatus status, String code, String message, List<ApiErrorResponse.FieldError> details) {
		return ResponseEntity.status(status).body(new ApiErrorResponse(code, message, details));
	}

	private String validationMessage(String message) {
		if (message == null) return "El valor no es válido.";
		return switch (message) {
			case "must not be blank" -> "Es obligatorio.";
			case "must not be null" -> "Es obligatorio.";
			case "must not be empty" -> "Selecciona al menos una opción.";
			case "must be a well-formed email address" -> "Ingresa un correo válido.";
			default -> "El valor no cumple con el formato o rango permitido.";
		};
	}
}
