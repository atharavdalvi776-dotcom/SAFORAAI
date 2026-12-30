package com.safora.api.exception;

import com.safora.api.dto.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Translates application and validation exceptions into consistent JSON error responses.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiError> handleValidationException(
			MethodArgumentNotValidException ex,
			HttpServletRequest request) {
		Map<String, String> fieldErrors = new LinkedHashMap<>();
		ex.getBindingResult().getFieldErrors()
				.forEach(err -> fieldErrors.putIfAbsent(err.getField(), err.getDefaultMessage()));

		log.warn("validation_failed path={} errors={}", request.getRequestURI(), fieldErrors.size());
		return buildError(HttpStatus.BAD_REQUEST, "Validation failed", request.getRequestURI(), fieldErrors);
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ResponseEntity<ApiError> handleConstraintViolation(
			ConstraintViolationException ex,
			HttpServletRequest request) {
		Map<String, String> fieldErrors = new LinkedHashMap<>();
		ex.getConstraintViolations()
				.forEach(v -> fieldErrors.putIfAbsent(v.getPropertyPath().toString(), v.getMessage()));

		log.warn("constraint_violation path={} errors={}", request.getRequestURI(), fieldErrors.size());
		return buildError(HttpStatus.BAD_REQUEST, "Constraint violation", request.getRequestURI(), fieldErrors);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ApiError> handleUnreadableBody(
			HttpMessageNotReadableException ex,
			HttpServletRequest request) {
		log.warn("malformed_request_body path={}", request.getRequestURI());
		return buildError(HttpStatus.BAD_REQUEST, "Malformed JSON request body", request.getRequestURI(), Map.of());
	}

	@ExceptionHandler(ResourceNotFoundException.class)
	public ResponseEntity<ApiError> handleNotFound(
			ResourceNotFoundException ex,
			HttpServletRequest request) {
		log.info("resource_not_found path={} message={}", request.getRequestURI(), ex.getMessage());
		return buildError(HttpStatus.NOT_FOUND, ex.getMessage(), request.getRequestURI(), Map.of());
	}

	@ExceptionHandler(IllegalArgumentException.class)
	public ResponseEntity<ApiError> handleIllegalArgument(
			IllegalArgumentException ex,
			HttpServletRequest request) {
		log.warn("bad_request path={} message={}", request.getRequestURI(), ex.getMessage());
		return buildError(HttpStatus.BAD_REQUEST, ex.getMessage(), request.getRequestURI(), Map.of());
	}

	@ExceptionHandler(RoutingServiceException.class)
	public ResponseEntity<ApiError> handleRoutingError(
			RoutingServiceException ex,
			HttpServletRequest request) {
		log.error("routing_service_error path={} message={}", request.getRequestURI(), ex.getMessage());
		return buildError(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), request.getRequestURI(), Map.of());
	}

	@ExceptionHandler(Exception.class)
	public ResponseEntity<ApiError> handleUnexpected(
			Exception ex,
			HttpServletRequest request) {
		log.error("unhandled_exception path={}", request.getRequestURI(), ex);
		return buildError(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred", request.getRequestURI(), Map.of());
	}

	private ResponseEntity<ApiError> buildError(
			HttpStatus status,
			String message,
			String path,
			Map<String, String> fieldErrors) {
		ApiError body = new ApiError(
				Instant.now(),
				status.value(),
				status.getReasonPhrase(),
				message,
				path,
				fieldErrors);
		return ResponseEntity.status(status).body(body);
	}
}
