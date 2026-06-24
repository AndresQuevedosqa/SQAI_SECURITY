package com.sqai.strategies.dto;

import com.sqai.strategies.entity.KnowledgeRule;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Map;

public class KnowledgeRuleDTO {
    private Long id;
    private Long orgId;
    private Long clientId;
    private Long productId;
    private Long moduleId;
    private String title;
    private String content;
    private String status;
    private String accessLevel;
    private int chunkCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long createdBy;
    private Map<String, Integer> anonymizationSummary;

    public KnowledgeRuleDTO() {}

    public KnowledgeRuleDTO(KnowledgeRule entity, Map<String, Integer> anonymizationSummary) {
        this.id = entity.getId();
        this.orgId = entity.getOrgId();
        this.clientId = entity.getClientId();
        this.productId = entity.getProductId();
        this.moduleId = entity.getModuleId();
        this.title = entity.getTitle();
        this.content = entity.getRule();
        this.status = entity.getStatus();
        this.accessLevel = computeAccessLevel(entity);
        this.chunkCount = computeChunkCount(entity.getChunkIds());
        this.createdAt = entity.getCreatedAt();
        this.updatedAt = entity.getUpdatedAt();
        this.createdBy = entity.getCreatedBy();
        this.anonymizationSummary = anonymizationSummary;
    }

    private static String computeAccessLevel(KnowledgeRule r) {
        if (r.getModuleId() != null) return "MODULE";
        if (r.getProductId() != null) return "PRODUCT";
        if (r.getClientId() != null) return "CLIENT";
        return "ORGANIZATION";
    }

    private static int computeChunkCount(String chunkIds) {
        if (chunkIds == null || chunkIds.isBlank()) return 0;
        return (int) Arrays.stream(chunkIds.split(","))
                           .filter(s -> !s.isBlank())
                           .count();
    }

    public Long getId() { return id; }
    public Long getOrgId() { return orgId; }
    public Long getClientId() { return clientId; }
    public Long getProductId() { return productId; }
    public Long getModuleId() { return moduleId; }
    public String getTitle() { return title; }
    public String getContent() { return content; }
    public String getStatus() { return status; }
    public String getAccessLevel() { return accessLevel; }
    public int getChunkCount() { return chunkCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public Long getCreatedBy() { return createdBy; }
    public Map<String, Integer> getAnonymizationSummary() { return anonymizationSummary; }
}
