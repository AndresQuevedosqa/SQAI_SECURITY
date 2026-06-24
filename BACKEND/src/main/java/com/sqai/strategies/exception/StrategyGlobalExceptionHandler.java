package com.sqai.strategies.exception;

import com.kraken.exceptions.IllegalOperationException;
import com.sqai.strategies.exception.RiskDomainException;
import com.sqai.strategies.exception.ServiceBusyException;
import com.sqai.strategies.service.StrategyService;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice(basePackages = "com.sqai.strategies")
public class StrategyGlobalExceptionHandler {

    @ExceptionHandler(RiskDomainException.class)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> handleRiskDomain(RiskDomainException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", ex.getMessage());
        body.put("code", ex.getCode());
        return new ResponseEntity<>(body, ex.getHttpStatus());
    }

    @ExceptionHandler(StrategyService.StrategyException.class)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> handleStrategyException(StrategyService.StrategyException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", ex.getMessage());
        body.put("code", ex.code);
        HttpStatus status = mapCodeToStatus(ex.code);
        return new ResponseEntity<>(body, status);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", ex.getMessage());
        body.put("code", "RULE_NOT_FOUND");
        return new ResponseEntity<>(body, HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> handleIllegalState(IllegalStateException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", ex.getMessage());
        body.put("code", "INVALID_STATE");
        return new ResponseEntity<>(body, HttpStatus.CONFLICT);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> handleValidation(MethodArgumentNotValidException ex) {
        boolean isActionField = ex.getBindingResult().getFieldErrors().stream()
                .anyMatch(fe -> "action".equals(fe.getField()));
        if (isActionField) {
            Map<String, Object> body = new HashMap<>();
            body.put("error", "El campo action tiene un valor fuera de los permitidos");
            body.put("code", "INVALID_ACTION");
            return new ResponseEntity<>(body, HttpStatus.BAD_REQUEST);
        }
        String errors = ex.getBindingResult().getFieldErrors().stream()
                .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                .collect(Collectors.joining(", "));
        Map<String, Object> body = new HashMap<>();
        body.put("error", errors);
        body.put("code", "VALIDATION_ERROR");
        return new ResponseEntity<>(body, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(ServiceBusyException.class)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> handleServiceBusy(ServiceBusyException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", ex.getMessage());
        body.put("code", "ANALYSIS_QUEUE_FULL");
        return new ResponseEntity<>(body, HttpStatus.SERVICE_UNAVAILABLE);
    }

    @ExceptionHandler(IllegalOperationException.class)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> handleIllegalOperation(IllegalOperationException ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", ex.getMessage());
        body.put("code", "ERR-01");
        return new ResponseEntity<>(body, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(Exception.class)
    @ResponseBody
    public ResponseEntity<Map<String, Object>> handleGenericException(Exception ex) {
        Map<String, Object> body = new HashMap<>();
        body.put("error", ex.getMessage());
        body.put("code", "ERR-99");
        return new ResponseEntity<>(body, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private HttpStatus mapCodeToStatus(String code) {
        return switch (code) {
            case "ERR-01", "ERR-05", "ERR-08", "ERR-10", "ERR-12" -> HttpStatus.BAD_REQUEST;
            case "ERR-06", "ERR-07", "ERR-11" -> HttpStatus.FORBIDDEN;
            default -> HttpStatus.BAD_REQUEST;
        };
    }
}
