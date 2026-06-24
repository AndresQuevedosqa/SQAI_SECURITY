package com.sqai.strategies.dto;

import java.time.LocalDateTime;

public class StatusUpdateResponse {
    private Long analysisId;
    private String status;
    private LocalDateTime updatedAt;

    public StatusUpdateResponse() {}

    public StatusUpdateResponse(Long analysisId, String status, LocalDateTime updatedAt) {
        this.analysisId = analysisId;
        this.status = status;
        this.updatedAt = updatedAt;
    }

    public Long getAnalysisId() { return analysisId; }
    public void setAnalysisId(Long analysisId) { this.analysisId = analysisId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
