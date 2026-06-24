package com.kraken.dto.responses.v1;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
/**
 * DTO de respuesta que representa estadísticas de la plataforma en una fecha determinada.
 * Se utiliza en operaciones de consulta para devolver métricas específicas de la plataforma, permitiendo analizar resultados y tendencias en función de un tipo
 * de dato y su valor total en una fecha concreta.
 */

@Data
@Builder
public class PlatformStatsDTO {
    private String type;
    private int total;
    private LocalDateTime date;

    public PlatformStatsDTO(String type, int total, LocalDateTime date) {
        this.type = type;
        this.total = total;
        this.date = date;
    }
}