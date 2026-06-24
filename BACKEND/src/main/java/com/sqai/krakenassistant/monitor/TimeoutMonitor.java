package com.sqai.krakenassistant.monitor;

import com.sqai.krakenassistant.entity.JobStatus;
import com.sqai.krakenassistant.entity.KrakenAssistantJob;
import com.sqai.krakenassistant.repository.KrakenAssistantJobRepository;
import com.sqai.krakenassistant.service.KrakenAssistantService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Component("krakenAssistantTimeoutMonitor")
public class TimeoutMonitor {

    private static final Logger log = LoggerFactory.getLogger(TimeoutMonitor.class);
    private static final String ERROR_CODE = "KRAKEN_AI_007_AI_TIMEOUT";
    private static final String CAUSE      = "ai_timeout_monitor";

    private final KrakenAssistantJobRepository jobRepo;
    private final KrakenAssistantService service;

    @Value("${kraken-assistant.job.timeout-minutes:5}")
    private int timeoutMinutes;

    public TimeoutMonitor(KrakenAssistantJobRepository jobRepo, KrakenAssistantService service) {
        this.jobRepo = jobRepo;
        this.service = service;
    }

    @Scheduled(fixedDelayString = "${kraken-assistant.timeout-monitor.fixed-delay-ms:60000}")
    public void checkStuckJobs() {
        Instant cutoff = Instant.now().minus(timeoutMinutes, ChronoUnit.MINUTES);

        // Jobs que sí arrancaron pero superaron el timeout
        List<KrakenAssistantJob> stuckStarted =
                jobRepo.findByStatusAndStartedAtBefore(JobStatus.IN_PROGRESS, cutoff);

        // Jobs encolados pero nunca tomados por el pool (pool lleno en el momento del encolado)
        List<KrakenAssistantJob> stuckQueued =
                jobRepo.findByStatusAndStartedAtIsNullAndCreatedAtBefore(JobStatus.IN_PROGRESS, cutoff);

        List<KrakenAssistantJob> all = new ArrayList<>(stuckStarted);
        all.addAll(stuckQueued);

        if (all.isEmpty()) return;

        log.warn("TimeoutMonitor: {} stuck IN_PROGRESS job(s) found (timeout={}min)", all.size(), timeoutMinutes);

        for (KrakenAssistantJob job : all) {
            try {
                service.failJob(job, ERROR_CODE, CAUSE, null,
                        durationMs(job, cutoff));
                log.info("TimeoutMonitor: failed job {} (started_at={})", job.getJobId(), job.getStartedAt());
            } catch (Exception ex) {
                log.error("TimeoutMonitor: error failing job {}: {}", job.getJobId(), ex.getMessage(), ex);
            }
        }
    }

    private long durationMs(KrakenAssistantJob job, Instant cutoff) {
        Instant ref = job.getStartedAt() != null ? job.getStartedAt() : job.getCreatedAt();
        if (ref == null) return 0L;
        return Math.max(0L, cutoff.toEpochMilli() - ref.toEpochMilli());
    }
}
