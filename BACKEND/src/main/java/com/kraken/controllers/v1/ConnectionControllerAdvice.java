package com.kraken.controllers.v1;

import com.kraken.dto.ApiResponse;
import com.kraken.exceptions.ConnectionAlreadyExistsException;
import com.kraken.exceptions.InvalidCredentialsException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.List;
import java.util.Map;

@RestControllerAdvice
public class ConnectionControllerAdvice {

    @ExceptionHandler(ConnectionAlreadyExistsException.class)
    public ResponseEntity<ApiResponse<Object>> handleConnectionAlreadyExists(ConnectionAlreadyExistsException ex) {
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of("field", "connection", "message", ex.getMessage())))
            .status(HttpStatus.CONFLICT.value())
            .build();
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<ApiResponse<Object>> handleInvalidCredentials(InvalidCredentialsException ex) {
        ApiResponse<Object> response = ApiResponse.builder()
            .success(false)
            .message(ex.getMessage())
            .errors(List.of(Map.of("field", "credentials", "message", ex.getMessage())))
            .status(HttpStatus.BAD_REQUEST.value())
            .build();
        return ResponseEntity.badRequest().body(response);
    }
}
