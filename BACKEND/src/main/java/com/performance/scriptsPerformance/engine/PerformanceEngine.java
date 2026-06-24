package com.performance.scriptsPerformance.engine;

import com.performance.scriptsPerformance.entity.PerformanceExecution;
import com.performance.scriptsPerformance.entity.PerformanceScript;

/**
 * Abstracción del motor de ejecución de performance.
 * Permite intercambiar implementaciones (JMeter embedded, JMeter remoto, k6, etc.)
 * sin modificar el servicio de negocio.
 */
public interface PerformanceEngine {

    /**
     * Inicia la ejecución de un script.
     * 
     * @param script el script a ejecutar
     * @param execution la ejecución registrada en BD
     * @param executionMode modo de ejecución (SMOKE, LOAD, STRESS)
     */
    void startExecution(PerformanceScript script, PerformanceExecution execution, String executionMode);

    /**
     * Inicia la ejecución de un script permitiendo seleccionar un step específico.
     * Si stepId es null o vacío, se ejecutan todos los steps habilitados.
     */
    default void startExecution(PerformanceScript script,
                                PerformanceExecution execution,
                                String executionMode,
                                String stepId) {
        startExecution(script, execution, executionMode);
    }

    /**
     * Cancela una ejecución en curso.
     * 
     * @param executionId ID de la ejecución a cancelar
     */
    void cancelExecution(String executionId);

    /**
     * Verifica si el motor está disponible.
     * 
     * @return true si el motor está listo para recibir ejecuciones
     */
    boolean isAvailable();
}
