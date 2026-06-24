package com.kraken.dto.responses.v1;

import lombok.Builder;
import lombok.Data;

// import java.time.LocalDate;
/**
 * DTO de respuesta que representa estadísticas históricas de ejecución de casos de prueba
 * en una fecha determinada.
 * Se utiliza en operaciones de consulta para devolver información histórica sobre el estado de ejecución de casos de prueba, permitiendo analizar tendencias
 * y métricas de calidad a lo largo del tiempo.
 */
@Data
@Builder
public class HistoricalStatsDTO {
    private String date;
    private int passed;
    private int failed;
    private int pending;

    public HistoricalStatsDTO(String date, int passed, int failed, int pending) {
        this.date = date;
        this.passed = passed;
        this.failed = failed;
        this.pending = pending;
    }
}