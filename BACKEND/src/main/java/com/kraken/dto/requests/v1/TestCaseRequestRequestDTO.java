/**
 * DTO de solicitud para registrar información relacionada con la generación y evaluación de casos de prueba.
 * Se utiliza para almacenar y transmitir información detallada sobre la generación, evaluación y revisión de casos de prueba, incluyendo métricas de uso de tokens,
 * resultados de aceptación y trazabilidad de usuarios.
 * </p>
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record TestCaseRequestRequestDTO(
        @NotBlank @Size(max = 255) String requestId,
        String prompt,
        String inputUser,
        String fileText,
        String output,
        String error,
        @NotBlank @Size(max = 255) String modelUsed,
        @NotBlank @Size(max = 255) String provider,
        Integer promptTokens,
        Integer completionTokens,
        Integer totalTokens,
        Integer testCasesCount,
        Integer acceptedTestCases,
        Integer modifiedTestCases,
        Integer discardedTestCases,
        String createdBy,
        LocalDateTime reviewEndDate,
        Long sectorId,
        Long serviceId,
        String libraryApplicationId
) {}

