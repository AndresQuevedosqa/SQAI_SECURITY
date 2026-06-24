/**
 * DTO de solicitud para alternar el estado de aceptación o rechazo de un caso de prueba.
 * Se utiliza en operaciones de aceptación o rechazo de solicitudes de casos de prueba, asegurando que los datos enviados cumplan con las validaciones básicas.
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record AcceptRejectToggleRequestDTO(
        @NotBlank String currentStatus,
        @Min(0) int index
) {}
