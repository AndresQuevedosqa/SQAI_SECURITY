/**
 * DTO de respuesta que representa la información de un tipo de prueba dentro del sistema.
 * Se utiliza en operaciones de consulta para devolver información detallada sobre los tipos de prueba registrados en el sistema, incluyendo su descripción,
 * identificadores y trazabilidad temporal.
 */

package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;

public record TestTypeResponseDTO(
        Long id,
        String slug,
        String name,
        String description,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
