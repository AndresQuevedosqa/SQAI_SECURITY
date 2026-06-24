package com.sqai.strategies.constants;

/**
 * Identificadores reservados para actores de sistema y procesos automáticos.
 * SYSTEM_PROCESS_ACTOR representa acciones internas automáticas (ej. timeouts, migraciones, jobs).
 * Nunca debe ser usado por usuarios reales ni asignado a cuentas humanas.
 */
public final class SystemActors {
    private SystemActors() {}

    /**
     * Identificador UUID para procesos automáticos — usado en lookups de User por UUID.
     */
    public static final String SYSTEM_PROCESS_ACTOR = "00000000-0000-0000-0000-000000000001";

    /**
     * Identificador Long para procesos automáticos — usado en RiskAuditLog.createdBy (Long).
     * El valor 0 indica acción generada por el sistema, no por un usuario humano.
     */
    public static final Long SYSTEM_ACTOR_ID = 0L;
}
