/**
 * DTO de solicitud para la creación o actualización de casos de prueba dentro del sistema.
 * Este DTO se utiliza en operaciones de creación, modificación y sincronización de casos de prueba,
 * permitiendo asociar información de negocio, servicio, estado de aprobación y trazabilidad de usuarios.
 * </p>
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record TestCaseRequestDTO(
        @Size(max = 100) String randomId,
        String testAutomationId,
        String requestId,
        String attributes,
        Long testTypeId,
        Long testStandardTransversalId,
        Long businessSectorId,
        Long serviceId,
        Boolean isApproved,
        String approvedById,
        String createdById,
        Boolean isSynced,
        LocalDateTime syncedAt
) {}

