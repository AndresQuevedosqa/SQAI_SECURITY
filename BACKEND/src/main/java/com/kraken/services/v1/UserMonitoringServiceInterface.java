package com.kraken.services.v1;
import com.kraken.dto.responses.v1.UserMonitoringResponseDTO;
public interface UserMonitoringServiceInterface {
    /**
     * Obtiene estadísticas de usuarios:
     * - Intentos fallidos acumulados
     * - Nuevos registros en los últimos días
     * - Usuarios bloqueados
     * - Tiempo promedio de bloqueo
     *
     * @return objeto UserMonitoringResponseDTO con las métricas
     */
    UserMonitoringResponseDTO getUserStats();
}
