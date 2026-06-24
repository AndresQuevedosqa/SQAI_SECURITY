/**
 * DTO de solicitud para la gestión de tipos de prueba dentro del sistema.
 * Este DTO se utiliza en operaciones de creación o actualización de tipos de prueba,
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TestTypeRequestDTO(
        @NotBlank @Size(max = 100) String slug,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 255) String description
) {}

