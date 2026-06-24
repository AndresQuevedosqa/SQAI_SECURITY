package com.sqai.krakenassistant.entity;

import com.sqai.krakenassistant.dto.InputType;
import com.sqai.krakenassistant.dto.JobSource;
import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "kraken_assistant_jobs")
public class KrakenAssistantJob {

    @Id
    @Column(name = "job_id", length = 36, nullable = false)
    private String jobId;

    @Column(name = "user_id", length = 36, nullable = false)
    private String userId;

    @Column(name = "organization_id", length = 36, nullable = false)
    private String organizationId;

    @Column(name = "test_case_id")
    private Long testCaseId;

    @Enumerated(EnumType.STRING)
    @Column(name = "input_type", nullable = false)
    private InputType inputType;

    @Column(name = "input_text_masked", columnDefinition = "TEXT", nullable = false)
    private String inputTextMasked;

    @Column(name = "masking_applied", nullable = false)
    private boolean maskingApplied = false;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false)
    private JobSource source;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private JobStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "result")
    private JobResult result;

    @Column(name = "result_json", columnDefinition = "LONGTEXT")
    private String resultJson;

    @Column(name = "error_code", length = 64)
    private String errorCode;

    @Column(name = "error_message", length = 512)
    private String errorMessage;

    @Column(name = "audit_id", length = 36)
    private String auditId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @PrePersist
    void onPersist() {
        if (createdAt == null) createdAt = Instant.now();
    }

    public KrakenAssistantJob() {}

    public String getJobId() { return jobId; }
    public void setJobId(String jobId) { this.jobId = jobId; }

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }

    public String getOrganizationId() { return organizationId; }
    public void setOrganizationId(String organizationId) { this.organizationId = organizationId; }

    public Long getTestCaseId() { return testCaseId; }
    public void setTestCaseId(Long testCaseId) { this.testCaseId = testCaseId; }

    public InputType getInputType() { return inputType; }
    public void setInputType(InputType inputType) { this.inputType = inputType; }

    public String getInputTextMasked() { return inputTextMasked; }
    public void setInputTextMasked(String inputTextMasked) { this.inputTextMasked = inputTextMasked; }

    public boolean isMaskingApplied() { return maskingApplied; }
    public void setMaskingApplied(boolean maskingApplied) { this.maskingApplied = maskingApplied; }

    public JobSource getSource() { return source; }
    public void setSource(JobSource source) { this.source = source; }

    public JobStatus getStatus() { return status; }
    public void setStatus(JobStatus status) { this.status = status; }

    public JobResult getResult() { return result; }
    public void setResult(JobResult result) { this.result = result; }

    public String getResultJson() { return resultJson; }
    public void setResultJson(String resultJson) { this.resultJson = resultJson; }

    public String getErrorCode() { return errorCode; }
    public void setErrorCode(String errorCode) { this.errorCode = errorCode; }

    public String getErrorMessage() { return errorMessage; }
    public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }

    public String getAuditId() { return auditId; }
    public void setAuditId(String auditId) { this.auditId = auditId; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getStartedAt() { return startedAt; }
    public void setStartedAt(Instant startedAt) { this.startedAt = startedAt; }

    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }
}