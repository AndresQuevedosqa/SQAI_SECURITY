package com.sqai.strategies.dto;

public class RecalculateResponse {
    private Long newAnalysisId;
    private Long previousAnalysisId;
    private String previousAnalysisNewStatus;
    private String status;
    private String pollUrl;

    public RecalculateResponse() {}

    public RecalculateResponse(Long newAnalysisId, Long previousAnalysisId,
                                String previousAnalysisNewStatus, String status, String pollUrl) {
        this.newAnalysisId = newAnalysisId;
        this.previousAnalysisId = previousAnalysisId;
        this.previousAnalysisNewStatus = previousAnalysisNewStatus;
        this.status = status;
        this.pollUrl = pollUrl;
    }

    public Long getNewAnalysisId() { return newAnalysisId; }
    public void setNewAnalysisId(Long newAnalysisId) { this.newAnalysisId = newAnalysisId; }

    public Long getPreviousAnalysisId() { return previousAnalysisId; }
    public void setPreviousAnalysisId(Long previousAnalysisId) { this.previousAnalysisId = previousAnalysisId; }

    public String getPreviousAnalysisNewStatus() { return previousAnalysisNewStatus; }
    public void setPreviousAnalysisNewStatus(String previousAnalysisNewStatus) {
        this.previousAnalysisNewStatus = previousAnalysisNewStatus;
    }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getPollUrl() { return pollUrl; }
    public void setPollUrl(String pollUrl) { this.pollUrl = pollUrl; }
}
