package com.kraken.services.v1;

import java.time.LocalDateTime;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import com.kraken.models.LoginRequest;
import com.kraken.models.Role;
import com.kraken.models.User;
import com.kraken.repositories.UserRepository;
import com.kraken.utilities.JwtUtil;
import org.springframework.http.HttpStatus;
import com.kraken.dto.ApiResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.transaction.annotation.Transactional;
/**
 * Servicio de autenticación para usuarios del sistema.
 * Implementa la interfaz y proporciona operaciones relacionadas con el inicio de sesión y la gestión de sesiones de usuario.
 */

@Service
public class AuthService implements AuthServiceInterface {
    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(AuthService.class);
    private static final int MAX_ATTEMPTS = 5;
    private static final int BLOCK_HOURS = 1;
    private static final String LOCKED_MESSAGE = "Credenciales inválidas. Intenta nuevamente más tarde.";
    private final Map<String, TransientLoginAttempt> transientAttempts = new ConcurrentHashMap<>();

    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final UserRepository userRepository;

    public AuthService(PasswordEncoder passwordEncoder, JwtUtil jwtUtil, UserRepository userRepository) {
        this.passwordEncoder = passwordEncoder;
        this.jwtUtil = jwtUtil;
        this.userRepository = userRepository;
    }

    @Override
    @Transactional
    public String refreshToken(String email) {
        try {
            User user = userRepository.findByEmail(email)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario no encontrado"));

            if (!user.isActive() || user.getDeletedAt() != null) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario inactivo o eliminado");
            }

            user.setTokenVersion(user.getTokenVersion() + 1);
            user.setLastLogin(LocalDateTime.now());
            userRepository.save(user);

            String role = user.getRoles().stream().findFirst().map(Role::getName).orElse("USER");
            String newToken = jwtUtil.generateToken(user.getEmail(), role, user.getTokenVersion());

            java.util.Map<String, Object> data = new java.util.HashMap<>();
            data.put("token", newToken);

            ApiResponse<java.util.Map<String, Object>> apiResponse = ApiResponse.<java.util.Map<String, Object>>builder()
                    .success(true)
                    .message("Token refrescado exitosamente")
                    .data(data)
                    .status(HttpStatus.OK.value())
                    .build();
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(apiResponse);
        } catch (ResponseStatusException e) {
            int status = e.getStatusCode() != null ? e.getStatusCode().value() : 401;
            ApiResponse<Object> apiResponse = ApiResponse.builder()
                    .success(false)
                    .message(e.getReason())
                    .status(status)
                    .build();
            try {
                return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(apiResponse);
            } catch (Exception ex) {
                return "{\"success\":false,\"message\":\"Error interno\",\"status\":" + status + "}";
            }
        } catch (Exception e) {
            logger.error("Error al refrescar token para {}: {}", email, e.getMessage(), e);
            ApiResponse<Object> apiResponse = ApiResponse.builder()
                    .success(false)
                    .message("Error interno al refrescar el token")
                    .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                    .build();
            try {
                return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(apiResponse);
            } catch (Exception ex) {
                return "{\"success\":false,\"message\":\"Error interno\",\"status\":500}";
            }
        }
    }

    @Override
    public String authenticate(LoginRequest loginRequest) {
        String identifier = normalizeIdentifier(loginRequest);
        logger.info("Auth attempt for identifier: {}", identifier);
        try {
            if (isTransientBlocked(identifier)) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, LOCKED_MESSAGE);
            }

            User user = userRepository.findByEmail(loginRequest.getEmail()).orElse(null);

            if (user == null) {
                int attempts = registerTransientFailedAttempt(identifier);
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, buildInvalidCredentialsMessage(attempts));
            }

            if (!user.isActive() || (user.getBlockedUntil() != null && user.getBlockedUntil().isAfter(LocalDateTime.now()))) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, LOCKED_MESSAGE);
            }

            if (!passwordEncoder.matches(loginRequest.getPassword(), user.getPassword())) {
                int attempts = user.getFailedAttempts() + 1;
                user.setFailedAttempts(attempts);

                if (attempts >= MAX_ATTEMPTS){
                    user.setBlockedUntil(LocalDateTime.now().plusHours(BLOCK_HOURS));
                    userRepository.save(user);
                    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, LOCKED_MESSAGE);
                }

                userRepository.save(user);
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, buildInvalidCredentialsMessage(attempts));
            }

            transientAttempts.remove(identifier);
            user.setFailedAttempts(0);
            user.setBlockedUntil(null);
            user.setLastLogin(LocalDateTime.now());
            user.setTokenVersion(user.getTokenVersion() + 1);
            userRepository.save(user);

            java.util.Map<String, Object> data = new java.util.HashMap<>();
            String role = user.getRoles().stream().findFirst().map(Role::getName).orElse("USER");
            data.put("token", jwtUtil.generateToken(user.getEmail(), role, user.getTokenVersion()));
            data.put("accountVerify", user.isAccountVerified());

            ApiResponse<java.util.Map<String, Object>> apiResponse = ApiResponse.<java.util.Map<String, Object>>builder()
                    .success(true)
                    .message("Login exitoso")
                    .data(data)
                    .status(HttpStatus.OK.value())
                    .build();
            return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(apiResponse);
        } catch (ResponseStatusException e) {
            int status = e.getStatusCode() != null ? e.getStatusCode().value() : 401;
            ApiResponse<Object> apiResponse = ApiResponse.builder()
                    .success(false)
                    .message(e.getReason())
                    .status(status)
                    .errors(java.util.List.of(java.util.Map.of(
                            "field", "general",
                        "message", e.getReason() != null ? e.getReason() : "Error de autenticación"
                    )))
                    .build();
            try {
                return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(apiResponse);
            } catch (Exception ex) {
                return "{\"success\":false,\"message\":\"Error interno serializando respuesta\",\"status\":" + status + "}";
            }
        } catch (Exception e) {
            ApiResponse<Object> apiResponse = ApiResponse.builder()
                    .success(false)
                    .message("Error interno de autenticación")
                    .status(HttpStatus.INTERNAL_SERVER_ERROR.value())
                    .errors(java.util.List.of(java.util.Map.of(
                            "field", "general",
                            "message", e.getMessage()
                    )))
                    .build();
            try {
                return new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(apiResponse);
            } catch (Exception ex) {
                return "{\"success\":false,\"message\":\"Error interno serializando respuesta\",\"status\":500}";
            }
        }
    }

    private String normalizeIdentifier(LoginRequest loginRequest) {
        String email = loginRequest.getEmail();
        if (email != null && !email.isBlank()) {
            return email.trim().toLowerCase();
        }
        String username = loginRequest.getUsername();
        if (username != null && !username.isBlank()) {
            return username.trim().toLowerCase();
        }
        return "unknown";
    }

    private String buildInvalidCredentialsMessage(int attempts) {
        int safeAttempts = Math.max(1, Math.min(attempts, MAX_ATTEMPTS));
        return "Credenciales inválidas. Intento " + safeAttempts + " de " + MAX_ATTEMPTS;
    }

    private boolean isTransientBlocked(String identifier) {
        TransientLoginAttempt attempt = transientAttempts.get(identifier);
        if (attempt == null) {
            return false;
        }
        if (attempt.blockedUntil != null && attempt.blockedUntil.isAfter(LocalDateTime.now())) {
            return true;
        }
        if (attempt.blockedUntil != null && !attempt.blockedUntil.isAfter(LocalDateTime.now())) {
            transientAttempts.remove(identifier);
        }
        return false;
    }

    private int registerTransientFailedAttempt(String identifier) {
        TransientLoginAttempt current = transientAttempts.get(identifier);
        LocalDateTime now = LocalDateTime.now();
        if (current == null || (current.blockedUntil != null && !current.blockedUntil.isAfter(now))) {
            current = new TransientLoginAttempt();
            current.failedAttempts = 0;
            current.blockedUntil = null;
        }

        current.failedAttempts++;
        if (current.failedAttempts >= MAX_ATTEMPTS) {
            current.blockedUntil = now.plusHours(BLOCK_HOURS);
        }
        transientAttempts.put(identifier, current);
        return current.failedAttempts;
    }

    private static class TransientLoginAttempt {
        private int failedAttempts;
        private LocalDateTime blockedUntil;
    }

    @Transactional
    public void updateLastLogin(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        user.setLastLogin(LocalDateTime.now());
        userRepository.save(user);
    }
}