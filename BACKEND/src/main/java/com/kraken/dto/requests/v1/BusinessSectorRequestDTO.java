/**
 * DTO de solicitud para la gestión de sectores de negocio.
 * Este DTO se utiliza en operaciones de creación o actualización de sectores de negocio, asegurando que los datos enviados cumplan con todas las validaciones
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BusinessSectorRequestDTO(
        @NotBlank @Size(max = 100) String slug,
        @NotBlank @Size(max = 255) String name,
        Boolean isActive
) {}

