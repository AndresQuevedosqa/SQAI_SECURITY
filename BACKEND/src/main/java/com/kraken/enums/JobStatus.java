package com.kraken.enums;

/**
 * Estados posibles de un job AI procesado por AiProxyService en modo async (F8).
 *
 * <p>Los registros legacy (anteriores a F8) tienen {@code status = NULL} en la
 * tabla {@code test_case_requests}. La capa de servicio los interpreta como
 * {@link #COMPLETED} para preservar compatibilidad sin tocar la data existente.
 *
 * @see com.kraken.services.v1.AiJobService
 * @since F8 (2026-06)
 */
public enum JobStatus {

    /** Job creado pero el @Async task aún no comenzó. Raro de observar. */
    PENDING,

    /** @Async task ejecutando, esperando respuesta de n8n. */
    RUNNING,

    /** Job terminado con éxito; resultado disponible en {@code output}. */
    COMPLETED,

    /** Job falló durante ejecución; detalle en {@code error}. */
    FAILED,

    /** Usuario solicitó cancelación. Si n8n responde después, output se persiste
     * pero el status sigue siendo CANCELLED (Q5: auditoría completa). */
    CANCELLED;

    /**
     * Convierte una cadena a JobStatus de manera segura. Devuelve {@link #COMPLETED}
     * para {@code null} (compatibilidad con registros legacy) o cualquier valor
     * desconocido. NUNCA lanza excepción — el sistema debe ser tolerante a estados
     * inesperados sin romper el flujo del proxy.
     *
     * @param value string del estado (puede ser null o desconocido)
     * @return JobStatus correspondiente, o COMPLETED como fallback seguro
     */
    public static JobStatus fromStringOrLegacy(String value) {
        if (value == null || value.isBlank()) {
            return COMPLETED;
        }
        try {
            return valueOf(value);
        } catch (IllegalArgumentException ex) {
            return COMPLETED;
        }
    }

    /** True si el job está en estado terminal (no se transitará a otro). */
    public boolean isTerminal() {
        return this == COMPLETED || this == FAILED || this == CANCELLED;
    }
}
