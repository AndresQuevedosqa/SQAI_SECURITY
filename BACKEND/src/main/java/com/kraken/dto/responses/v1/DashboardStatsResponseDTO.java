package com.kraken.dto.responses.v1;

import lombok.Builder;
import lombok.Data;

/**
 * DTO de respuesta que representa estadísticas generales del tablero (dashboard) relacionadas con casos de prueba.
 * Se utiliza en operaciones de consulta para mostrar métricas consolidadas en el dashboard, proporcionando una visión rápida del estado de las pruebas, su efectividad y el rendimiento general.
 */
@Data
@Builder
public class DashboardStatsResponseDTO {
    private long totalTestCases;
    private long passedTestCases;
    private long failedTestCases;
    private double successRate;
}