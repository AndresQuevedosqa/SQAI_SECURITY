package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.LocalDateTime;

public record KnowledgeBaseRecordResponseDTO(
        Long id,
        String sector,
                String service,
                String flow,
                String title,
                String description,
        boolean isSynced,
        LocalDateTime syncedAt,
                String testStandardTransversal,
                String outputTypeFormat,
                String detail,
                String testType,
                boolean isApprove,
        String approvedBy,
        String sourceTestCaseId,
        LocalDateTime deletedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

        @JsonProperty("servicio")
        public String servicioLegacy() {
                return service;
        }

        @JsonProperty("flujoNegocio")
        public String flujoNegocioLegacy() {
                return flow;
        }

        @JsonProperty("titulo")
        public String tituloLegacy() {
                return title;
        }

        @JsonProperty("resumenDescripcion")
        public String resumenDescripcionLegacy() {
                return description;
        }

        @JsonProperty("isAprovve")
        public boolean isAprovveLegacy() {
                return isApprove;
        }
}
