package com.kraken.controllers.v1;

import com.kraken.models.LoginRequest;
import com.kraken.services.v1.AuthServiceInterface;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

/**
 * Controlador REST para la autenticación de usuarios.
 * Expone endpoints
 * Para procesar solicitudes de inicio de sesión
 */

@RestController
@RequestMapping({"/api/v1/auth", "/api/auth", "/auth"})
public class AuthController {
    @Autowired
    private AuthServiceInterface authService;

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest loginRequest) {
        String response = authService.authenticate(loginRequest);
        try {
            com.fasterxml.jackson.databind.JsonNode node = new com.fasterxml.jackson.databind.ObjectMapper().readTree(response);
            int status = node.has("status") ? node.get("status").asInt(200) : 200;
            return ResponseEntity.status(status).body(response);
        } catch (Exception e) {
            return ResponseEntity.ok(response);
        }
    }

    @PostMapping("/refresh")
    public ResponseEntity<?> refresh() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return ResponseEntity.status(401).body("{\"success\":false,\"message\":\"No autenticado\",\"status\":401}");
        }
        String email = authentication.getName();
        String response = authService.refreshToken(email);
        try {
            com.fasterxml.jackson.databind.JsonNode node = new com.fasterxml.jackson.databind.ObjectMapper().readTree(response);
            int status = node.has("status") ? node.get("status").asInt(200) : 200;
            return ResponseEntity.status(status).body(response);
        } catch (Exception e) {
            return ResponseEntity.ok(response);
        }
    }
}
