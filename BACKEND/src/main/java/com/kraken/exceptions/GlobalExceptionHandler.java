
package com.kraken.exceptions;

import com.kraken.dto.ApiResponse;
import com.sqai.strategies.service.StrategyService;
import jakarta.validation.ConstraintViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
/**
 * Manejador global de excepciones para la aplicación.
 * Este manejador garantiza que las respuestas de error sean uniformes y fáciles de consumir por los clientes de la API
 */
@ControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(StrategyService.StrategyException.class)
    @ResponseBody
    public ResponseEntity<ApiResponse<Object>> handleStrategyException(StrategyService.StrategyException ex) {
        HttpStatus status = switch (ex.code) {
            case "ERR-01", "ERR-05", "ERR-10", "ERR-12", "ERR-13", "ERR-14", "ERR-15" -> HttpStatus.BAD_REQUEST;
            case "ERR-06", "ERR-07", "ERR-11" -> HttpStatus.FORBIDDEN;
            case "ERR-08" -> HttpStatus.UNSUPPORTED_MEDIA_TYPE;
            case "ERR-09" -> HttpStatus.PAYLOAD_TOO_LARGE;
            default -> HttpStatus.BAD_REQUEST;
        };

        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of(
                "field", "general",
                "message", ex.getMessage()
            )))
            .status(status.value())
            .build();

        return ResponseEntity.status(status).body(response);
    }

    @ExceptionHandler(LockedOrInvalidCaseException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    @ResponseBody
    public ResponseEntity<ApiResponse<Object>> handleLockedOrInvalidCaseException(LockedOrInvalidCaseException ex) {
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of(
                "field", "operation",
                "message", ex.getMessage()
            )))
            .status(HttpStatus.CONFLICT.value())
            .build();
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(CaseNotLockedException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    @ResponseBody
    public ResponseEntity<ApiResponse<Object>> handleCaseNotLockedException(CaseNotLockedException ex) {
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of(
                "field", "operation",
                "message", ex.getMessage()
            )))
            .status(HttpStatus.CONFLICT.value())
            .build();
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(TooManyCasesException.class)
    @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
    @ResponseBody
    public ResponseEntity<ApiResponse<Object>> handleTooManyCasesException(TooManyCasesException ex) {
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of(
                "field", "testCaseIds",
                "message", ex.getMessage()
            )))
            .status(HttpStatus.UNPROCESSABLE_ENTITY.value())
            .build();
        return ResponseEntity.unprocessableEntity().body(response);
    }

        // Mantener compatibilidad con el formato anterior para Custom*Exception
        @ExceptionHandler(CustomIllegalArgumentException.class)
        public ResponseEntity<Object> handleIllegalArgument(
            CustomIllegalArgumentException ex, WebRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", HttpStatus.BAD_REQUEST.value());
        body.put("error", "Invalid Argument");
        body.put("message", ex.getMessage());
        body.put("path", request.getDescription(false).replace("uri=", ""));
        return new ResponseEntity<>(body, HttpStatus.BAD_REQUEST);
        }

        @ExceptionHandler(CustomIllegalStateException.class)
        public ResponseEntity<Object> handleIllegalState(
            CustomIllegalStateException ex, WebRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", HttpStatus.CONFLICT.value());
        body.put("error", "Invalid State");
        body.put("message", ex.getMessage());
        body.put("path", request.getDescription(false).replace("uri=", ""));
        return new ResponseEntity<>(body, HttpStatus.CONFLICT);
        }

        // --- NUEVO: Manejo uniforme con ApiResponse ---
        @ExceptionHandler(MethodArgumentNotValidException.class)
        @ResponseStatus(HttpStatus.UNPROCESSABLE_ENTITY)
        @ResponseBody
        public ResponseEntity<ApiResponse<Object>> handleValidationException(MethodArgumentNotValidException ex) {
        System.err.println("[DEBUG][GlobalExceptionHandler] MethodArgumentNotValidException: " + ex.getMessage());
        ex.printStackTrace();
        List<Map<String, String>> errors = ex.getBindingResult().getFieldErrors().stream()
            .map(error -> Map.of(
                "field", error.getField(),
                "message", error.getDefaultMessage()
            )).collect(Collectors.toList());
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message("Error de validación")
            .errors(errors)
            .status(HttpStatus.UNPROCESSABLE_ENTITY.value())
            .build();
        return ResponseEntity.unprocessableEntity().body(response);
        }

        @ExceptionHandler(ConstraintViolationException.class)
        @ResponseStatus(HttpStatus.BAD_REQUEST)
        @ResponseBody
        public ResponseEntity<ApiResponse<Object>> handleConstraintViolation(ConstraintViolationException ex) {
        System.err.println("[DEBUG][GlobalExceptionHandler] ConstraintViolationException: " + ex.getMessage());
        ex.printStackTrace();
        List<Map<String, String>> errors = ex.getConstraintViolations().stream()
            .map(violation -> Map.of(
                "field", violation.getPropertyPath().toString(),
                "message", violation.getMessage()
            )).collect(Collectors.toList());
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message("Error de restricción de datos")
            .errors(errors)
            .status(HttpStatus.BAD_REQUEST.value())
            .build();
        return ResponseEntity.badRequest().body(response);
        }

        @ExceptionHandler(ResourceNotFoundException.class)
        @ResponseStatus(HttpStatus.FORBIDDEN)
        @ResponseBody
        public ResponseEntity<ApiResponse<Object>> handleResourceNotFound(ResourceNotFoundException ex) {
        // For contract: always return 404 for not found
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of(
                "field", "general",
                "message", ex.getMessage()
            )))
            .status(HttpStatus.NOT_FOUND.value())
            .build();
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
        }

        @ExceptionHandler(DestinationNotFoundException.class)
        @ResponseBody
        public ResponseEntity<ApiResponse<Object>> handleDestinationNotFound(DestinationNotFoundException ex) {
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of(
                "field", "destination",
                "message", ex.getMessage()
            )))
            .status(HttpStatus.UNPROCESSABLE_ENTITY.value())
            .build();
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(response);
        }

        @ExceptionHandler(UnsupportedProviderException.class)
        @ResponseBody
        public ResponseEntity<ApiResponse<Object>> handleUnsupportedProvider(UnsupportedProviderException ex) {
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of(
                "field", "provider",
                "message", ex.getMessage()
            )))
            .status(HttpStatus.UNPROCESSABLE_ENTITY.value())
            .build();
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(response);
        }

        @ExceptionHandler(AuthException.class)
        @ResponseBody
        public ResponseEntity<ApiResponse<Object>> handleAuthException(AuthException ex) {
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of(
                "field", "credentials",
                "message", ex.getMessage()
            )))
            .status(HttpStatus.UNAUTHORIZED.value())
            .build();
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(response);
        }

        @ExceptionHandler(PermissionException.class)
        @ResponseBody
        public ResponseEntity<ApiResponse<Object>> handlePermissionException(PermissionException ex) {
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of(
                "field", "permissions",
                "message", ex.getMessage()
            )))
            .status(HttpStatus.FORBIDDEN.value())
            .build();
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
        }

        @ExceptionHandler(ProviderUnavailableException.class)
        @ResponseBody
        public ResponseEntity<ApiResponse<Object>> handleProviderUnavailable(ProviderUnavailableException ex) {
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of(
                "field", "provider",
                "message", ex.getMessage()
            )))
            .status(HttpStatus.SERVICE_UNAVAILABLE.value())
            .build();
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(response);
        }

    @ExceptionHandler(IllegalOperationException.class)
    @ResponseBody
    public ResponseEntity<ApiResponse<Object>> handleIllegalOperation(IllegalOperationException ex) {
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of(
                "field", "operation",
                "message", ex.getMessage()
            )))
            .status(HttpStatus.BAD_REQUEST.value())
            .build();
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(response);
    }

        @ExceptionHandler(ResponseStatusException.class)
        @ResponseBody
        public ResponseEntity<ApiResponse<Object>> handleResponseStatusException(ResponseStatusException ex) {
        String reason = ex.getReason() != null ? ex.getReason() : "Error en la solicitud";
        boolean isNotFound = reason.toLowerCase().contains("not found") || reason.toLowerCase().contains("notfound");
        int status = isNotFound ? HttpStatus.INTERNAL_SERVER_ERROR.value() : ex.getStatusCode().value();
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(reason)
            .errors(List.of(Map.of(
                "field", "general",
                "message", reason
            )))
            .status(status)
            .build();
        return ResponseEntity.status(status).body(response);
        }

        @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
        @ResponseBody
        public ResponseEntity<ApiResponse<Object>> handleNoResourceFound(Exception ex) {
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message("Recurso no encontrado")
            .errors(List.of(Map.of(
                "field", "general",
                "message", ex.getMessage()
            )))
            .status(HttpStatus.NOT_FOUND.value())
            .build();
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(response);
        }

        @ExceptionHandler(Exception.class)
        @ResponseBody
        public ResponseEntity<ApiResponse<Object>> handleGeneralException(Exception ex) {
        String safeMessage = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message("Problema con el servidor. Vuelva a intentarlo.")
            .errors(List.of(Map.of(
                "field", "general",
                "message", safeMessage
            )))
            .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
            .build();
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
        }
    
}