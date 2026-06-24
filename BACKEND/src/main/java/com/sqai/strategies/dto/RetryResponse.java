package com.sqai.strategies.dto;

import java.time.LocalDateTime;

public class RetryResponse {
    private Long newAnalysisId;
    private Long previousAnalysisId;
    private String status;
    private LocalDateTime startedAt;
    private String pollUrl;

    public RetryResponse() {}

    public RetryResponse(Long newAnalysisId, Long previousAnalysisId, String status,
                          LocalDateTime startedAt, String pollUrl) {
        this.newAnalysisId = newAnalysisId;
        this.previousAnalysisId = previousAnalysisId;
        this.status = status;
        this.startedAt = startedAt;
        this.pollUrl = pollUrl;
    }

    public Long getNewAnalysisId() { return newAnalysisId; }
    public void setNewAnalysisId(Long newAnalysisId) { this.newAnalysisId = newAnalysisId; }

    public Long getPreviousAnalysisId() { return previousAnalysisId; }
    public void setPreviousAnalysisId(Long previousAnalysisId) { this.previousAnalysisId = previousAnalysisId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public String getPollUrl() { return pollUrl; }
    public void setPollUrl(String pollUrl) { this.pollUrl = pollUrl; }
}
