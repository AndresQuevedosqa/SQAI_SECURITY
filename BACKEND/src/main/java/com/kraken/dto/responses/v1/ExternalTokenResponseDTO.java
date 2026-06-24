/**
 * DTO de respuesta que representa la información de un token externo asociado a un servicio de integración.
 * Utiliza en operaciones de consulta para devolver información detallada sobre tokens externos registrados en el sistema, incluyendo credenciales disponibles,
 * fechas de expiración y metadatos asociados.
 */
package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;
import java.util.Map;

public record ExternalTokenResponseDTO(
        Long id,
        String externalService,
        String url,
        String username,
        boolean hasPassword,
        boolean hasAccessToken,
        boolean hasRefreshToken,
        LocalDateTime expiresAt,
        Map<String, Object> metadata,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}

