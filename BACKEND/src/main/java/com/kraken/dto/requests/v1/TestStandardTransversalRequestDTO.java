/**
 * DTO de solicitud para la gestión de estándares transversales de prueba dentro del sistema.
 * Este DTO se utiliza en operaciones de creación o actualización de estándares transversales de prueba,
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TestStandardTransversalRequestDTO(
        @NotBlank @Size(max = 100) String slug,
        @NotBlank @Size(max = 255) String name,
        @Size(max = 255) String description,
        Boolean isActive
) {}

