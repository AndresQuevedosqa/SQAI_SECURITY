package com.sqai.strategies.dto;

import java.time.LocalDateTime;

public class CaseActionResponse {
    private Long caseId;
    private String status;
    private Long approvedBy;
    private LocalDateTime updatedAt;

    public CaseActionResponse() {}

    public CaseActionResponse(Long caseId, String status, Long approvedBy, LocalDateTime updatedAt) {
        this.caseId = caseId;
        this.status = status;
        this.approvedBy = approvedBy;
        this.updatedAt = updatedAt;
    }

    public Long getCaseId() { return caseId; }
    public void setCaseId(Long caseId) { this.caseId = caseId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Long getApprovedBy() { return approvedBy; }
    public void setApprovedBy(Long approvedBy) { this.approvedBy = approvedBy; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
