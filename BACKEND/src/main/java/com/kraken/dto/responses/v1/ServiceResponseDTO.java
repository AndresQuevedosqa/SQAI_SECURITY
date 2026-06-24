/**
 * DTO de respuesta que representa la información de un servicio dentro del sistema.
 * Se da en operaciones de consulta para devolver información detallada sobre los servicios registrados en el sistema, incluyendo su estado de actividad,
 * sector de negocio asociado y trazabilidad temporal.
 */

package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;

public record ServiceResponseDTO(
        Long id,
        String slug,
        String name,
        Long businessSectorId,
        boolean isActive,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
