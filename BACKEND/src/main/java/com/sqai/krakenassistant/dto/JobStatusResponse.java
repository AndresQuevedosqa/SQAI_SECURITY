package com.sqai.krakenassistant.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobStatusResponse {

    @JsonProperty("job_id")
    private String jobId;

    @JsonProperty("status")
    private String status;

    // Present when status = COMPLETED
    @JsonProperty("result")
    private String result;

    @JsonProperty("input_type")
    private InputType inputType;

    @JsonProperty("audit_id")
    private String auditId;

    @JsonProperty("test_case_id")
    private String testCaseId;

    @JsonProperty("masking_applied")
    private Boolean maskingApplied;

    @JsonProperty("steps")
    private List<GeneratedStep> steps;

    @JsonProperty("mapped_count")
    private Integer mappedCount;

    @JsonProperty("ambiguous_count")
    private Integer ambiguousCount;

    @JsonProperty("unmapped_count")
    private Integer unmappedCount;

    @JsonProperty("completed_at")
    private Instant completedAt;

    // Present when status = FAILED
    @JsonProperty("error")
    private KrakenAiErrorResponse error;

    @JsonProperty("failed_at")
    private Instant failedAt;

    // Present when status = IN_PROGRESS
    @JsonProperty("created_at")
    private Instant createdAt;

    public JobStatusResponse() {}

    public String getJobId() { return jobId; }
    public void setJobId(String jobId) { this.jobId = jobId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public String getResult() { return result; }
    public void setResult(String result) { this.result = result; }

    public InputType getInputType() { return inputType; }
    public void setInputType(InputType inputType) { this.inputType = inputType; }

    public String getAuditId() { return auditId; }
    public void setAuditId(String auditId) { this.auditId = auditId; }

    public String getTestCaseId() { return testCaseId; }
    public void setTestCaseId(String testCaseId) { this.testCaseId = testCaseId; }

    public Boolean getMaskingApplied() { return maskingApplied; }
    public void setMaskingApplied(Boolean maskingApplied) { this.maskingApplied = maskingApplied; }

    public List<GeneratedStep> getSteps() { return steps; }
    public void setSteps(List<GeneratedStep> steps) { this.steps = steps; }

    public Integer getMappedCount() { return mappedCount; }
    public void setMappedCount(Integer mappedCount) { this.mappedCount = mappedCount; }

    public Integer getAmbiguousCount() { return ambiguousCount; }
    public void setAmbiguousCount(Integer ambiguousCount) { this.ambiguousCount = ambiguousCount; }

    public Integer getUnmappedCount() { return unmappedCount; }
    public void setUnmappedCount(Integer unmappedCount) { this.unmappedCount = unmappedCount; }

    public Instant getCompletedAt() { return completedAt; }
    public void setCompletedAt(Instant completedAt) { this.completedAt = completedAt; }

    public KrakenAiErrorResponse getError() { return error; }
    public void setError(KrakenAiErrorResponse error) { this.error = error; }

    public Instant getFailedAt() { return failedAt; }
    public void setFailedAt(Instant failedAt) { this.failedAt = failedAt; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}