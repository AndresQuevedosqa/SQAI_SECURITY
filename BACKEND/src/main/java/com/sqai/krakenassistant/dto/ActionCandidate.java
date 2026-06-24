package com.sqai.krakenassistant.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class ActionCandidate {

    @JsonProperty("action_id")
    private String actionId;

    @JsonProperty("action_label")
    private String actionLabel;

    public ActionCandidate() {}

    public ActionCandidate(String actionId, String actionLabel) {
        this.actionId = actionId;
        this.actionLabel = actionLabel;
    }

    public String getActionId() { return actionId; }
    public void setActionId(String actionId) { this.actionId = actionId; }

    public String getActionLabel() { return actionLabel; }
    public void setActionLabel(String actionLabel) { this.actionLabel = actionLabel; }
}