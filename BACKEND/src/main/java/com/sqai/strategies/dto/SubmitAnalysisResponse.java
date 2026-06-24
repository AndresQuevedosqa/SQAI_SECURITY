package com.sqai.strategies.dto;

import java.time.LocalDateTime;

public class SubmitAnalysisResponse {
    private Long analysisId;
    private String status;
    private LocalDateTime startedAt;
    private LocalDateTime timeoutAt;
    private String pollUrl;

    public SubmitAnalysisResponse() {}

    public SubmitAnalysisResponse(Long analysisId, String status, LocalDateTime startedAt,
                                   LocalDateTime timeoutAt, String pollUrl) {
        this.analysisId = analysisId;
        this.status = status;
        this.startedAt = startedAt;
        this.timeoutAt = timeoutAt;
        this.pollUrl = pollUrl;
    }

    public Long getAnalysisId() { return analysisId; }
    public void setAnalysisId(Long analysisId) { this.analysisId = analysisId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getStartedAt() { return startedAt; }
    public void setStartedAt(LocalDateTime startedAt) { this.startedAt = startedAt; }

    public LocalDateTime getTimeoutAt() { return timeoutAt; }
    public void setTimeoutAt(LocalDateTime timeoutAt) { this.timeoutAt = timeoutAt; }

    public String getPollUrl() { return pollUrl; }
    public void setPollUrl(String pollUrl) { this.pollUrl = pollUrl; }
}
