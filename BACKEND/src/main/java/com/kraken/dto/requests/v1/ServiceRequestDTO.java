/**
 * DTO de solicitud para la gestión de servicios dentro del sistema.
 * Se utiliza en operaciones de creación o actualización de servicios,
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ServiceRequestDTO(
        @NotBlank @Size(max = 100) String slug,
        @NotBlank @Size(max = 255) String name,
        @NotNull Long businessSectorId,
        Boolean isActive
) {}
