package com.miraclesoft.chatapplication.exception;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.TimeoutException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.google.genai.errors.ApiException;
import com.google.genai.errors.GenAiIOException;
import com.miraclesoft.chatapplication.dto.ApiErrorResponse;

import jakarta.servlet.http.HttpServletRequest;

@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	// Handle ownership and resource-not-found errors raised by chat history APIs.
	@ExceptionHandler(ResponseStatusException.class)
	public ResponseEntity<ApiErrorResponse> handleResponseStatus(ResponseStatusException exception,
			HttpServletRequest request) {

		HttpStatus status = HttpStatus.valueOf(exception.getStatusCode().value());
		String message = exception.getReason() == null ? status.getReasonPhrase() : exception.getReason();

		ApiErrorResponse response = new ApiErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(),
				status == HttpStatus.NOT_FOUND ? "RESOURCE_NOT_FOUND" : "REQUEST_REJECTED", message,
				request.getRequestURI());

		return ResponseEntity.status(status).body(response);
	}

	// Invalid enum values and malformed JSON are client errors, not server errors.
	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ApiErrorResponse> handleUnreadableMessage(HttpMessageNotReadableException exception,
			HttpServletRequest request) {

		ApiErrorResponse response = new ApiErrorResponse(Instant.now(), HttpStatus.BAD_REQUEST.value(),
				HttpStatus.BAD_REQUEST.getReasonPhrase(), "INVALID_REQUEST_BODY",
				"Invalid request body or modelPreference value.", request.getRequestURI());

		return ResponseEntity.badRequest().body(response);
	}

	// 1. Handle AI provider and unexpected runtime exceptions
	@ExceptionHandler(RuntimeException.class)
	public ResponseEntity<ApiErrorResponse> handleRuntimeException(RuntimeException exception,
			HttpServletRequest request) {

		Throwable cause = findRootProviderCause(exception);

		HttpStatus status;
		String errorCode;
		String message;

		if (cause instanceof ApiException apiException) {

			int providerStatus = apiException.code();

			if (providerStatus == 429) {

				status = HttpStatus.TOO_MANY_REQUESTS;
				errorCode = "AI_QUOTA_EXCEEDED";
				message = "AI service quota or rate limit has been reached. Please try again later.";

			} else if (providerStatus == 503 || providerStatus == 529 || providerStatus == 500
					|| providerStatus == 502) {

				status = HttpStatus.SERVICE_UNAVAILABLE;
				errorCode = "AI_MODEL_UNAVAILABLE";
				message = "The AI model is temporarily unavailable. Please try again later.";

			} else if (providerStatus == 408 || providerStatus == 504) {

				status = HttpStatus.GATEWAY_TIMEOUT;
				errorCode = "AI_PROVIDER_TIMEOUT";
				message = "The AI provider took too long to respond. Please try again.";

			} else {

				status = HttpStatus.BAD_GATEWAY;
				errorCode = "AI_PROVIDER_ERROR";
				message = "The AI provider could not process your request.";
			}

		} else if (isTimeout(cause)) {

			status = HttpStatus.GATEWAY_TIMEOUT;
			errorCode = "AI_PROVIDER_TIMEOUT";
			message = "The AI provider took too long to respond. Please try again.";

		} else if (cause instanceof GenAiIOException) {

			status = HttpStatus.BAD_GATEWAY;
			errorCode = "AI_CONNECTION_ERROR";
			message = "Unable to communicate with the AI provider. Please try again.";

		} else {

			status = HttpStatus.INTERNAL_SERVER_ERROR;
			errorCode = "INTERNAL_SERVER_ERROR";
			message = "An unexpected error occurred. Please try again later.";
		}

		// Log the failure with its classification
		log.error("Request failed | Error code: {} | HTTP status: {} | Path: {}", errorCode, status.value(),
				request.getRequestURI(), exception);

		ApiErrorResponse response = new ApiErrorResponse(Instant.now(), status.value(), status.getReasonPhrase(),
				errorCode, message, request.getRequestURI());

		return ResponseEntity.status(status).body(response);
	}

	// 2. Find provider-related exceptions in the cause chain
	private Throwable findRootProviderCause(Throwable exception) {

		Throwable current = exception;
		Throwable deepest = exception;

		while (current != null) {

			if (current instanceof ApiException || current instanceof GenAiIOException
					|| current instanceof SocketTimeoutException || current instanceof HttpTimeoutException
					|| current instanceof TimeoutException) {

				return current;
			}

			deepest = current;
			current = current.getCause();
		}

		return deepest;
	}

	// 3. Identify timeout exceptions
	private boolean isTimeout(Throwable exception) {

		Throwable current = exception;

		while (current != null) {

			if (current instanceof SocketTimeoutException || current instanceof HttpTimeoutException
					|| current instanceof TimeoutException) {

				return true;
			}

			current = current.getCause();
		}

		return false;
	}

	// 4. Handle duplicate email registration
	@ExceptionHandler(EmailAlreadyExistsException.class)
	public ResponseEntity<Map<String, String>> handleDuplicateEmail(EmailAlreadyExistsException exception) {

		log.warn("Registration rejected because email already exists.");

		return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", exception.getMessage()));
	}

	// 5. Handle invalid login credentials
	@ExceptionHandler(BadCredentialsException.class)
	public ResponseEntity<Map<String, String>> handleBadCredentials(BadCredentialsException exception) {

		log.warn("Authentication failed due to invalid credentials.");

		return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", "Invalid email or password"));
	}

	// 6. Handle request validation errors
	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException exception,
			HttpServletRequest request) {

		String message = exception.getBindingResult().getFieldErrors().stream()
				.map(error -> error.getField() + ": " + error.getDefaultMessage()).findFirst()
				.orElse("Invalid request data.");

		log.warn("Request validation failed | Path: {} | Reason: {}", request.getRequestURI(), message);

		ApiErrorResponse response = new ApiErrorResponse(Instant.now(), HttpStatus.BAD_REQUEST.value(),
				HttpStatus.BAD_REQUEST.getReasonPhrase(), "VALIDATION_ERROR", message, request.getRequestURI());

		return ResponseEntity.badRequest().body(response);
	}

	// 7. Handle illegal application state
	@ExceptionHandler(IllegalStateException.class)
	public ResponseEntity<Map<String, String>> handleIllegalState(IllegalStateException exception) {

		log.error("Application state error occurred.", exception);

		return ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(Map.of("message", "Unable to process the request"));
	}
}