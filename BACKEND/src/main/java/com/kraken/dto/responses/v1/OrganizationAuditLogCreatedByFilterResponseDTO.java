package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Respuesta del filtro created_by para auditoría de organizaciones.
 */
public record OrganizationAuditLogCreatedByFilterResponseDTO(
        @JsonProperty("created_by")
        List<CreatedByOptionDTO> createdBy
) {

    public record CreatedByOptionDTO(
            String id,
            String name,
            String action,
            String details,
            @JsonProperty("created_at")
            LocalDateTime createdAt
    ) {
    }
}
