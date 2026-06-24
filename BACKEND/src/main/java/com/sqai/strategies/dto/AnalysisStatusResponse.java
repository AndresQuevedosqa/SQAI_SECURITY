package com.sqai.strategies.dto;

import com.sqai.strategies.entity.RiskItem;
import com.sqai.strategies.entity.SuggestedCase;
import java.time.LocalDateTime;
import java.util.List;

public class AnalysisStatusResponse {
    private Long analysisId;
    private String status;

    // EN_PROGRESO shape
    private LocalDateTime startedAt;
    private LocalDateTime timeoutAt;
    private String pollUrl;

    // GENERADO / ACEPTADO / RECHAZADO / RECALCULADO shape
    private Integer globalScore;
    private Boolean knowledgeAlert;
    private List<RiskItem> risks;
    private List<SuggestedCase> suggestedCases;

    // FALLIDO shape
    private String errorMessage;

    public AnalysisStatusResponse() {}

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

    public Integer getGlobalScore() { return globalScore; }
    public void setGlobalScore(Integer globalScore) { this.globalScore = globalScore; }

    public Boolean getKnowledgeAlert() { return knowledgeAlert; }
    public void setKnowledgeAlert(Boolean knowledgeAlert) { this.knowledgeAlert = knowledgeAlert; }

    public List<RiskItem> getRisks() { return risks; }
    public void setRisks(List<RiskItem> risks) { this.risks = risks; }

    public List<SuggestedCase> getSuggestedCases() { return suggestedCases; }
    public void setSuggestedCases(List<SuggestedCase> suggestedCases) { this.suggestedCases = suggestedCases; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
}
