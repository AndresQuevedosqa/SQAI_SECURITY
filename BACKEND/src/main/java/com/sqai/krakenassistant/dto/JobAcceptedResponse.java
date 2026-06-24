package com.sqai.krakenassistant.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

public class JobAcceptedResponse {

    @JsonProperty("job_id")
    private String jobId;

    @JsonProperty("status")
    private String status = "IN_PROGRESS";

    @JsonProperty("created_at")
    private Instant createdAt;

    @JsonProperty("polling_url")
    private String pollingUrl;

    @JsonProperty("polling_interval_ms")
    private int pollingIntervalMs = 2000;

    public JobAcceptedResponse() {}

    public JobAcceptedResponse(String jobId, Instant createdAt, String pollingUrl) {
        this.jobId = jobId;
        this.createdAt = createdAt;
        this.pollingUrl = pollingUrl;
    }

    public String getJobId() { return jobId; }
    public void setJobId(String jobId) { this.jobId = jobId; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public String getPollingUrl() { return pollingUrl; }
    public void setPollingUrl(String pollingUrl) { this.pollingUrl = pollingUrl; }

    public int getPollingIntervalMs() { return pollingIntervalMs; }
    public void setPollingIntervalMs(int pollingIntervalMs) { this.pollingIntervalMs = pollingIntervalMs; }
}