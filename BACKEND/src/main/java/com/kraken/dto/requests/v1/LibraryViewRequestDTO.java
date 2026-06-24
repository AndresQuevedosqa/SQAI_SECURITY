/**
 * DTO de solicitud para la gestión de vistas de librería.
 * Este DTO se utiliza en operaciones de creación o actualización de vistas dentro de una librería,
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record LibraryViewRequestDTO(
    @NotBlank(message = "Name is required")
    String name,
    
    @NotNull(message = "Library Application ID is required")
    String libraryApplicationId
) {}