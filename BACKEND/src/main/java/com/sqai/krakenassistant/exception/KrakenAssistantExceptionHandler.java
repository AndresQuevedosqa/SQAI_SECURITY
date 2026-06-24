package com.sqai.krakenassistant.exception;

import com.sqai.krakenassistant.dto.KrakenAiErrorResponse;
import com.sqai.krakenassistant.service.KrakenAiException;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSource;
import org.springframework.context.NoSuchMessageException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.sqai.krakenassistant")
public class KrakenAssistantExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(KrakenAssistantExceptionHandler.class);
    private static final String CODE_VALIDATION = "KRAKEN_AI_003_INPUT_INVALID";
    private static final String CODE_INTERNAL    = "KRAKEN_AI_999_INTERNAL";

    private final MessageSource messageSource;

    public KrakenAssistantExceptionHandler(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @ExceptionHandler(KrakenAiException.class)
    public ResponseEntity<KrakenAiErrorResponse> handleKrakenAi(
            KrakenAiException ex, HttpServletRequest request) {

        String code    = ex.getErrorCode();
        String message = resolveMessage(code, ex.getMessage());
        String action  = resolveUserAction(code);
        String traceId = traceId(request);

        log.warn("FEAT-14 KrakenAiException [{}] traceId={} path={}", code, traceId, request.getRequestURI());

        return ResponseEntity
                .status(ex.getHttpStatus())
                .body(new KrakenAiErrorResponse(code, message, blankToNull(action), traceId));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<KrakenAiErrorResponse> handleValidation(
            MethodArgumentNotValidException ex, HttpServletRequest request) {

        String detail = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        String message = resolveMessage(CODE_VALIDATION, detail);
        String action  = resolveUserAction(CODE_VALIDATION);
        String traceId = traceId(request);

        log.warn("FEAT-14 validation error traceId={} fields={}", traceId, detail);

        return ResponseEntity
                .badRequest()
                .body(new KrakenAiErrorResponse(CODE_VALIDATION, message, blankToNull(action), traceId));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<KrakenAiErrorResponse> handleGeneric(
            Exception ex, HttpServletRequest request) {

        String traceId = traceId(request);
        // Log complete details server-side only; never expose to client
        log.error("FEAT-14 unexpected error traceId={} path={}", traceId, request.getRequestURI(), ex);

        String message = resolveMessage(CODE_INTERNAL, "Error inesperado.");
        String action  = resolveUserAction(CODE_INTERNAL);
        return ResponseEntity
                .status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new KrakenAiErrorResponse(CODE_INTERNAL, message, blankToNull(action), traceId));
    }

    // ── helpers ────────────────────────────────────────────────────────────────

    private String resolveMessage(String code, String fallback) {
        try {
            return messageSource.getMessage("kraken.ai.error." + code + ".message", null, Locale.getDefault());
        } catch (NoSuchMessageException e) {
            return fallback != null ? fallback : "Error inesperado.";
        }
    }

    private String resolveUserAction(String code) {
        try {
            return messageSource.getMessage("kraken.ai.error." + code + ".user_action", null, Locale.getDefault());
        } catch (NoSuchMessageException e) {
            return null;
        }
    }

    private static String traceId(HttpServletRequest request) {
        String header = request.getHeader("X-Request-ID");
        return (header != null && !header.isBlank()) ? header : UUID.randomUUID().toString();
    }

    private static String blankToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
