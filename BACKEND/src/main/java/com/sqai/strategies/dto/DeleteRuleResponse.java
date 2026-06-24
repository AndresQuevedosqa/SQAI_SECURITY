package com.sqai.strategies.dto;

import java.time.LocalDateTime;

public class DeleteRuleResponse {

    private Long ruleId;
    private String status;
    private LocalDateTime deletedAt;

    public DeleteRuleResponse(Long ruleId, String status, LocalDateTime deletedAt) {
        this.ruleId = ruleId;
        this.status = status;
        this.deletedAt = deletedAt;
    }

    public Long getRuleId() { return ruleId; }
    public String getStatus() { return status; }
    public LocalDateTime getDeletedAt() { return deletedAt; }
}
