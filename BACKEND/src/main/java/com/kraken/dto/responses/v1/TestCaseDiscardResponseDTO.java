package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * DTO de respuesta que representa la información de un registro de descarte de caso de prueba.
 * Utilizado para devolver la información completa del historial de descarte creado.
 */
@Data
@Builder
public class TestCaseDiscardResponseDTO {
    @JsonProperty("id")
    private String id;

    @JsonProperty("discarded_by")
    private String discardedBy;

    @JsonProperty("discarded_at")
    private LocalDateTime discardedAt;

    private String reason;

    @JsonProperty("organization_id")
    private String organizationId;

    private String status;

    @JsonProperty("case_type")
    private String caseType;

    @JsonProperty("leader_action")
    private String leaderAction;

    @JsonProperty("leader_comments")
    private String leaderComments;

    @JsonProperty("reviewed_by")
    private String reviewedBy;

    @JsonProperty("reviewed_at")
    private LocalDateTime reviewedAt;

    @JsonProperty("created_by")
    private String createdBy;

    @JsonProperty("expiration_date")
    private LocalDateTime expirationDate;
}
