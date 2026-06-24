package com.sqai.strategies.dto;

import lombok.Data;

import java.util.Date;

@Data
public class StrategyVersionResponse {
    private Long strategyId;
    private Integer version;
    private String status;
    private String createdBy;
    private String orgId;
    private String inputText;
    private String systemType;
    private String stack;
    private String[] nfrs;
    private String[] constraints;
    private String output;
    private Date createdAt;
    private Date updatedAt;
    private Date reviewedAt;
    private String reviewedBy;
    private String rejectionComment;
    private Boolean archived;
}
