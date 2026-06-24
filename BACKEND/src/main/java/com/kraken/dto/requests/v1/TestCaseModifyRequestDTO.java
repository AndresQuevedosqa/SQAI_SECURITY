/**
 * DTO de solicitud para modificar un caso de prueba existente dentro del sistema.
 * El DTO se utiliza en operaciones de modificación de casos de prueba, asegurando que los datos enviados cumplan con las validaciones básicas de formato y longitud,
 * y permitiendo asociar el caso de prueba a un sector de negocio específico.
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TestCaseModifyRequestDTO(
        @NotBlank String requestId,
        @Min(0) int index,
        @NotBlank @Size(max = 255) String title,
        @NotBlank @Size(max = 4000) String description,
        @Size(max = 4000) String detail,
        @Size(max = 255) String businessSector
) {}

