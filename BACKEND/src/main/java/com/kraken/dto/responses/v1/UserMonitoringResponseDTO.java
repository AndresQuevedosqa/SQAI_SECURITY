package com.kraken.dto.responses.v1;
import lombok.Builder;
import lombok.Data;
/**
 * DTO que encapsula estadísticas de monitoreo de usuarios.
 * Se usa en UserMonitoringService para devolver métricas
 * como intentos fallidos, nuevos registros y bloqueos.
 */
@Data
@Builder
public class UserMonitoringResponseDTO {
    // Total de intentos fallidos acumulados en el sistema
    private long failedAttempts;
    // Cantidad de usuarios registrados en los últimos 7 días
    private long newRegistrations;
    // Cantidad de usuarios bloqueados actualmente
    private long blockedUsers;
    // Tiempo promedio de bloqueo en minutos
    private long avgBlockTimeMinutes;
}

