/**
 * DTO de respuesta que representa el resultado de una solicitud de modificación de casos de prueba.
 * Utiliza operaciones de consulta para devolver información detallada sobre las modificaciones realizadas a casos de prueba, incluyendo métricas de aceptación,
 * cambios, descartes y el estado final junto con la representación JSON del caso.
 */

package com.kraken.dto.responses.v1;

public record TestCaseRequestModifyResponseDTO(
        int testCasesCount,
        int acceptedTestCases,
        int modifiedTestCases,
        int discardedTestCases,
        String newStatus,
        String testCaseJson
) {}

