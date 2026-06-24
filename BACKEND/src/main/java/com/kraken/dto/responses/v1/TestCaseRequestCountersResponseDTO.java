/**
 * DTO de respuesta que representa los contadores asociados a solicitudes de casos de prueba.
 * Utiliza operaciones de consulta para devolver gestión de solicitudes de casos de prueba
 */

package com.kraken.dto.responses.v1;

public record TestCaseRequestCountersResponseDTO(
        int testCasesCount,
        int acceptedTestCases,
        int modifiedTestCases,
        int discardedTestCases,
        String newStatus
) {}

