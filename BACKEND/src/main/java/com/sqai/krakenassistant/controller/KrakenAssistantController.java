package com.sqai.krakenassistant.controller;

import com.kraken.annotations.CheckOrganizationActive;
import com.kraken.annotations.RequirePermission;
import com.kraken.annotations.SuppressBodyLog;
import com.kraken.enums.Permission;
import com.sqai.krakenassistant.dto.CreateJobRequest;
import com.sqai.krakenassistant.dto.JobAcceptedResponse;
import com.sqai.krakenassistant.dto.JobStatusResponse;
import com.sqai.krakenassistant.service.KrakenAssistantService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;

@RestController
@RequestMapping("/api/v1/automations/ai-assistant")
public class KrakenAssistantController {

    private final KrakenAssistantService service;

    public KrakenAssistantController(KrakenAssistantService service) {
        this.service = service;
    }

    @PostMapping("/jobs")
    @CheckOrganizationActive
    @RequirePermission(Permission.KRAKEN_ASSISTANT_USE)
    @SuppressBodyLog
    public ResponseEntity<JobAcceptedResponse> createJob(@Valid @RequestBody CreateJobRequest request) {
        JobAcceptedResponse accepted = service.createJob(request);
        return ResponseEntity
                .accepted()
                .location(URI.create(accepted.getPollingUrl()))
                .body(accepted);
    }

    @GetMapping("/jobs/{jobId}")
    @CheckOrganizationActive
    @RequirePermission(Permission.KRAKEN_ASSISTANT_USE)
    public ResponseEntity<JobStatusResponse> getJobStatus(@PathVariable String jobId) {
        return ResponseEntity.ok(service.getJobStatus(jobId));
    }
}
