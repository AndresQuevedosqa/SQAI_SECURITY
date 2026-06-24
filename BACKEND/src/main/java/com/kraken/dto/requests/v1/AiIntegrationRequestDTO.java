/**
 * DTO de solicitud para la integración con un proveedor de inteligencia artificial.
 *
 * Este DTO se utiliza para configurar y registrar integraciones con proveedores externos de IA,
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AiIntegrationRequestDTO(
        @NotNull Long aiProviderId,
        @NotBlank String apiKey,
        @Size(max = 255) String model,
        Integer timeout
) {}
