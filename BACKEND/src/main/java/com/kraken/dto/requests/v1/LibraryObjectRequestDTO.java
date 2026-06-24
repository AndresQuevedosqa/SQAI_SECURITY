/**
 * DTO de solicitud para la gestión de objetos dentro de una librería.
 * Este DTO se utiliza en operaciones de creación o actualización de objetos dentro de librerías,
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;

public record LibraryObjectRequestDTO(
    @NotBlank String name,
    @NotBlank String type,
    @NotBlank String value,
    String libraryViewId
) {}