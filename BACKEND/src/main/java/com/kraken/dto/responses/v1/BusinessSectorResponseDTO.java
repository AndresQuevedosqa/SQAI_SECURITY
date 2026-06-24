/**
 * DTO de respuesta que representa la información de un sector de negocio dentro del sistema.
 * Se utiliza en operaciones de consulta para devolver información detallada sobre los sectores de negocio registrados en el sistema, incluyendo su estado de actividad
 * y trazabilidad de creación y actualización.
 */
package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;
import java.util.List;

public record BusinessSectorResponseDTO(
        Long id,
        String slug,
        String name,
        boolean isActive,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<BusinessSectorServiceOptionDTO> services
) {}

