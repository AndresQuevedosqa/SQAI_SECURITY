/**
 * DTO de solicitud para recomendar un caso de prueba dentro del sistema.
 * Se utiliza en operaciones de recomendación de casos de prueba, asegurando que los datos enviados cumplan con las validaciones básicas
 * </p>
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record TestCaseRecommendRequestDTO(
        @NotBlank String requestId,
        @Min(0) int index
) {}
