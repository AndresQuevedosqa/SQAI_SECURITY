/**
 * DTO de respuesta que representa la información de un prompt dentro del sistema.
 * Trabaja en operaciones de consulta para devolver información detallada sobre los prompts registrados en el sistema, incluyendo su estado de aprobación,
 * visibilidad, autoría y trazabilidad temporal.
 */

package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;

public record PromptResponseDTO(
        Long id,
        String name,
        String description,
        boolean shared,
        boolean approved,
        String createdByUserId,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        Integer master
) {}
