/**
 * DTO de respuesta que representa la información detallada de un caso de prueba dentro del sistema.
 * Este DTO se utiliza en operaciones de consulta para devolver información completa sobre los casos de prueba registrados en el sistema, incluyendo sus atributos,
 * aprobaciones, sincronización y trazabilidad temporal.
 */

package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;

public record TestCaseResponseDTO(
        String id,
        String randomId,
        String testAutomationId,
        String attributes,
        String testTypeId,
        String testStandardTransversalId,
        String businessSectorId,
        String serviceId,
        boolean isApproved,
        String approvedById,
        String createdById,
        String createdBy,
        boolean isSynced,       
        LocalDateTime syncedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        String libraryApplicationId
) {}
