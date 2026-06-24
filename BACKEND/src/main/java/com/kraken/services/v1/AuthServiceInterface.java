package com.kraken.services.v1;

import com.kraken.models.LoginRequest;

/**
 * Interfaz para el servicio de autenticación
 */
public interface AuthServiceInterface {
    
    /**
     * Autentica un usuario y genera un token JWT
     * @param loginRequest Objeto con credenciales de login
     * @return Token JWT generado
     * @throws org.springframework.web.server.ResponseStatusException Si las credenciales son inválidas
     */
    String authenticate(LoginRequest loginRequest);

    /**
     * Refresca el token JWT del usuario autenticado.
     * Incrementa el tokenVersion, invalidando el token anterior.
     * @param email Email del usuario actualmente autenticado
     * @return Nuevo token JWT
     */
    String refreshToken(String email);
}