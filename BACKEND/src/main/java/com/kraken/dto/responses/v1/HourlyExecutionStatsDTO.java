package com.kraken.dto.responses.v1;

import lombok.Builder;
import lombok.Data;

/**
 * DTO de respuesta que representa estadísticas de ejecución de casos de prueba
 * agrupadas por hora específica.
 * Se utiliza en operaciones de consulta para devolver información detallada sobre el estado de ejecución de casos de prueba en intervalos horarios,
 * permitiendo analizar patrones de éxito, fallos y pendientes a lo largo del día.
 */

@Data
@Builder
public class HourlyExecutionStatsDTO {
    private String hour;
    private int passed;
    private int failed;
    private int pending;

    public HourlyExecutionStatsDTO(String hour, int passed, int failed, int pending) {
        this.hour = hour;
        this.passed = passed;
        this.failed = failed;
        this.pending = pending;
    }
}