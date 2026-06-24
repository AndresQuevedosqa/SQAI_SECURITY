/**
 * DTO de respuesta que representa la información de un estándar transversal de prueba dentro del sistema.
 * Se utiliza en operaciones de consulta para devolver información detallada sobre los estándares transversales de prueba registrados en el sistema, incluyendo
 * su estado de actividad, descripción y trazabilidad temporal.
 */

package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;

public record TestStandardTransversalResponseDTO(
        Long id,
        String slug,
        String name,
        String description,
        boolean isActive,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}

