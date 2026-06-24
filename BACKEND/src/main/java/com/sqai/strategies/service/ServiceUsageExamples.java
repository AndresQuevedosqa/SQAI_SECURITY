package com.sqai.strategies.service;

import java.util.Arrays;
import java.util.List;

/**
 * Ejemplos de uso para servicios utilitarios agregados al backend.
 * No se utiliza en producción, solo como referencia para desarrolladores.
 */
public class ServiceUsageExamples {
    public void deduplicationExample() {
        DeduplicationService deduplicationService = new DeduplicationService();
        List<String> lista = Arrays.asList("A", "B", "A", "C", "B");
        List<String> sinDuplicados = deduplicationService.deduplicate(lista);
        // Resultado: [A, B, C]
    }

    // public void timeoutMonitorExample() {
    //     // TimeoutMonitor ahora requiere beans inyectados por Spring, no se puede instanciar directamente
    //     // TimeoutMonitor timeoutMonitor = new TimeoutMonitor();
    //     // String opId = "op-001";
    //     // timeoutMonitor.registerTimeout(opId, 5000L); // 5 segundos
    //     // ...ejecutar operación...
    //     // boolean excedido = timeoutMonitor.isTimedOut(opId);
    //     // timeoutMonitor.cancelTimeout(opId);
    // }
}
