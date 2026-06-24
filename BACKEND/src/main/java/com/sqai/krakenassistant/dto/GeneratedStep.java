package com.sqai.krakenassistant.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class GeneratedStep {

    @JsonProperty("order")
    private int order;

    @JsonProperty("status")
    private StepStatus status;

    // Solo presente cuando status = MAPPED
    @JsonProperty("action_id")
    private String actionId;

    @JsonProperty("action_label")
    private String actionLabel;

    @JsonProperty("parameters")
    private Map<String, Object> parameters;

    // Solo presente cuando status = AMBIGUOUS
    @JsonProperty("candidates")
    private List<ActionCandidate> candidates;

    @JsonProperty("original_text")
    private String originalText;

    public GeneratedStep() {}

    public int getOrder() { return order; }
    public void setOrder(int order) { this.order = order; }

    public StepStatus getStatus() { return status; }
    public void setStatus(StepStatus status) { this.status = status; }

    public String getActionId() { return actionId; }
    public void setActionId(String actionId) { this.actionId = actionId; }

    public String getActionLabel() { return actionLabel; }
    public void setActionLabel(String actionLabel) { this.actionLabel = actionLabel; }

    public Map<String, Object> getParameters() { return parameters; }
    public void setParameters(Map<String, Object> parameters) { this.parameters = parameters; }

    public List<ActionCandidate> getCandidates() { return candidates; }
    public void setCandidates(List<ActionCandidate> candidates) { this.candidates = candidates; }

    public String getOriginalText() { return originalText; }
    public void setOriginalText(String originalText) { this.originalText = originalText; }
}