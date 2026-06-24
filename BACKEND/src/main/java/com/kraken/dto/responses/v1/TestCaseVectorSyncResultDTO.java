/**
 * DTO de respuesta que representa el resultado de un proceso de sincronización de vectores de casos de prueba.
 * Este DTO se utiliza en operaciones de consulta para devolver información detallada
 * sobre los resultados incluyendo métricas de éxito, fallos y mensajes de estado que facilitan el análisis del proceso.
 */

package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;
import java.util.List;

public record TestCaseVectorSyncResultDTO(
        String action,
        int total,
        int success,
        int failed,
        List<String> failedIds,
        String message,
        LocalDateTime executionDate
) {}

