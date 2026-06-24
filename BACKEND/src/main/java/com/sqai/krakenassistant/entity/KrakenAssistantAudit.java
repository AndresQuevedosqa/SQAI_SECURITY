package com.sqai.krakenassistant.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "kraken_assistant_audit")
public class KrakenAssistantAudit {

    @Id
    @Column(name = "audit_id", length = 36, nullable = false)
    private String auditId;

    // Sin FK constraint — audit log inmutable (lección 7 FEAT-14)
    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "organization_id", length = 36, nullable = false)
    private String organizationId;

    @Column(name = "test_case_id")
    private Long testCaseId;

    @Column(name = "prompt_masked", columnDefinition = "LONGTEXT", nullable = false)
    private String promptMasked;

    @Column(name = "ai_response_raw", columnDefinition = "LONGTEXT")
    private String aiResponseRaw;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false)
    private JobResult result;

    // Valores: ai_timeout, ai_invalid_response, no_catalog_match,
    // masking_unprocessable, ai_integration_error, cross_org_attempt, internal_error
    @Column(name = "cause", length = 64)
    private String cause;

    @Column(name = "mapped_steps_count", nullable = false)
    private int mappedStepsCount = 0;

    @Column(name = "ambiguous_steps_count", nullable = false)
    private int ambiguousStepsCount = 0;

    @Column(name = "unmapped_steps_count", nullable = false)
    private int unmappedStepsCount = 0;

    @Column(name = "masking_applied", nullable = false)
    private boolean maskingApplied = false;

    @Column(name = "duration_ms")
    private Integer durationMs;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onPersist() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public KrakenAssistantAudit() {}

    public String getAuditId() { return auditId; }
    public void setAuditId(String auditId) { this.auditId = auditId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getOrganizationId() { return organizationId; }
    public void setOrganizationId(String organizationId) { this.organizationId = organizationId; }

    public Long getTestCaseId() { return testCaseId; }
    public void setTestCaseId(Long testCaseId) { this.testCaseId = testCaseId; }

    public String getPromptMasked() { return promptMasked; }
    public void setPromptMasked(String promptMasked) { this.promptMasked = promptMasked; }

    public String getAiResponseRaw() { return aiResponseRaw; }
    public void setAiResponseRaw(String aiResponseRaw) { this.aiResponseRaw = aiResponseRaw; }

    public JobResult getResult() { return result; }
    public void setResult(JobResult result) { this.result = result; }

    public String getCause() { return cause; }
    public void setCause(String cause) { this.cause = cause; }

    public int getMappedStepsCount() { return mappedStepsCount; }
    public void setMappedStepsCount(int mappedStepsCount) { this.mappedStepsCount = mappedStepsCount; }

    public int getAmbiguousStepsCount() { return ambiguousStepsCount; }
    public void setAmbiguousStepsCount(int ambiguousStepsCount) { this.ambiguousStepsCount = ambiguousStepsCount; }

    public int getUnmappedStepsCount() { return unmappedStepsCount; }
    public void setUnmappedStepsCount(int unmappedStepsCount) { this.unmappedStepsCount = unmappedStepsCount; }

    public boolean isMaskingApplied() { return maskingApplied; }
    public void setMaskingApplied(boolean maskingApplied) { this.maskingApplied = maskingApplied; }

    public Integer getDurationMs() { return durationMs; }
    public void setDurationMs(Integer durationMs) { this.durationMs = durationMs; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}