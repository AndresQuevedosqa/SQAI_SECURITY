package com.sqai.strategies.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public class CaseActionRequest {

    @NotBlank
    @Pattern(regexp = "APPROVE|REJECT")
    private String action;

    private Long approverId;

    public String getAction() { return action; }
    public void setAction(String action) { this.action = action; }

    public Long getApproverId() { return approverId; }
    public void setApproverId(Long approverId) { this.approverId = approverId; }
}
