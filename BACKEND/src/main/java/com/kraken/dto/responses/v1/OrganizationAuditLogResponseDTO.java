package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;

/**
 * DTO de respuesta que representa un registro de auditoría de organización.
 */
public record OrganizationAuditLogResponseDTO(
        Long id,
        String organizationId,
        String action,
        String createdBy,
        String details,
        LocalDateTime createdAt
) {
}
