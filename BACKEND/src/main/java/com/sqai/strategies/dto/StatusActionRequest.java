package com.sqai.strategies.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class StatusActionRequest {

    @NotBlank
    @Pattern(regexp = "ACCEPT|REJECT")
    private String action;

    private boolean newKnowledgeWorthy = false;

    private Long approverId;

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public boolean isNewKnowledgeWorthy() { return newKnowledgeWorthy; }
    public void setNewKnowledgeWorthy(boolean newKnowledgeWorthy) { this.newKnowledgeWorthy = newKnowledgeWorthy; }

    public Long getApproverId() { return approverId; }
    public void setApproverId(Long approverId) { this.approverId = approverId; }
}
