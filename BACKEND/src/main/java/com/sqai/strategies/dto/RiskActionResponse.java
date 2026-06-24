package com.sqai.strategies.dto;

import java.time.LocalDateTime;

public class RiskActionResponse {
    private Long riskId;
    private String status;
    private Long updatedBy;
    private LocalDateTime updatedAt;

    public RiskActionResponse() {}

    public RiskActionResponse(Long riskId, String status, Long updatedBy, LocalDateTime updatedAt) {
        this.riskId = riskId;
        this.status = status;
        this.updatedBy = updatedBy;
        this.updatedAt = updatedAt;
    }

    public Long getRiskId() { return riskId; }
    public void setRiskId(Long riskId) { this.riskId = riskId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getUpdatedBy() { return updatedBy; }
    public void setUpdatedBy(Long updatedBy) { this.updatedBy = updatedBy; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
