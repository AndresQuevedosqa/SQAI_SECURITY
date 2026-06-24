/**
 * DTO de solicitud para gestionar tokens externos de integración con servicios de terceros.
 * Este DTO se utiliza en operaciones de creación, actualización o sincronización de credenciales externas,
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;
import java.util.Map;

public record ExternalTokenRequestDTO(
        @NotBlank @Size(max = 255) String externalService,
        @Size(max = 255) String url,
        @Size(max = 255) String username,
        String password,
        String accessToken,
        @Size(max = 255) String refreshToken,
        LocalDateTime expiresAt,
        Map<String, Object> metadata
) {}

