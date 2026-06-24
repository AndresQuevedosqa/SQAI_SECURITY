package com.kraken.dto.responses.v1;

import com.fasterxml.jackson.annotation.JsonProperty;

import com.fasterxml.jackson.annotation.JsonIgnore;

public record ExportCaseResultResponseDTO(
    @JsonProperty("test_case_id") String testCaseId,
    String status,
    @JsonProperty("external_id") String externalId,
    @JsonProperty("external_url") String externalUrl,
    @JsonProperty("error_detail") String errorDetail,
    @JsonProperty("provider_case_reference") String providerCaseReference
) {
    // Constructor para compatibilidad con llamadas antiguas (sin testCaseId)
    public ExportCaseResultResponseDTO(String status, String externalId, String externalUrl, String errorDetail, String providerCaseReference) {
        this(null, status, externalId, externalUrl, errorDetail, providerCaseReference);
    }
    // Método de compatibilidad para obtener el ID
    @JsonIgnore
    public String testCaseId() {
        return testCaseId;
    }
}
