/**
 * DTO de respuesta que representa la información de una integración con un proveedor de IA.
 * Se utiliza en operaciones de consulta para devolver información detallada sobre las integraciones de IA configuradas en el sistema, incluyendo proveedor,
 * modelo, configuración de tiempo de espera y trazabilidad de creación y actualización.
 */
package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;

public record AiIntegrationResponseDTO(
        Long id,
        Long aiProviderId,
        String aiProviderName,
        String model,
        Integer timeout,
        boolean hasApiKey,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
