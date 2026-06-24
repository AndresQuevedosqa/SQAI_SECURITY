/**
 * DTO de respuesta que representa la información de un proveedor de IA dentro del sistema.
 * Se utiliza en operaciones de consulta para devolver información detallada sobre los proveedores de IA configurados en el sistema, incluyendo sus parámetros de configuración
 * y trazabilidad de creación y actualización.
 */
package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;
import java.util.Map;

public record AiProviderResponseDTO(
        Long id,
        String name,
        String description,
        Map<String, Object> parameters,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}

