package com.sqai.strategies.jobs;

import com.sqai.strategies.entity.Strategy;
import com.sqai.strategies.entity.StrategyGenerationJob;
import com.sqai.strategies.entity.StrategyVersion;
import com.sqai.strategies.repository.StrategyGenerationJobRepository;
import com.sqai.strategies.repository.StrategyRepository;
import com.sqai.strategies.repository.StrategyVersionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class StrategyMaintenanceJobs {
    private final StrategyGenerationJobRepository strategyGenerationJobRepository;
    private final StrategyVersionRepository strategyVersionRepository;
    private final StrategyRepository strategyRepository;

    @Value("${strategy.jobs.expire-after-minutes:10}")
    private int jobExpireAfterMinutes;

    @Value("${strategy.jobs.version-archive-after-days:90}")
    private int versionArchiveAfterDays;

    @Scheduled(cron = "${strategy.jobs.cleanup-expired-cron:0 */10 * * * *}")
    @Transactional
    public void cleanupExpiredJobs() {
        expireStaleGenerationJobs();
    }

    @Scheduled(cron = "${strategy.jobs.archive-versions-cron:0 2 * * * *}")
    @Transactional
    public void archiveStaleVersions() {
        archiveInactiveGeneratedVersions();
    }

    public int expireStaleGenerationJobs() {
        Date cutoff = Date.from(Instant.now().minus(jobExpireAfterMinutes, ChronoUnit.MINUTES));
        List<StrategyGenerationJob> staleJobs = strategyGenerationJobRepository
            .findByStatusInAndCreatedAtBefore(List.of("QUEUED", "RUNNING", "PROCESSING"), cutoff);

        if (staleJobs.isEmpty()) {
            return 0;
        }

        Date now = new Date();
        for (StrategyGenerationJob job : staleJobs) {
            job.setStatus("EXPIRED");
            job.setCurrentStage("EXPIRED");
            job.setProgressPct(100);
            job.setCompletedAt(now);
            if (job.getErrorMessage() == null) {
                job.setErrorMessage("Job expirado por exceder el TTL de procesamiento");
            }
        }

        strategyGenerationJobRepository.saveAll(staleJobs);
        return staleJobs.size();
    }

    public int archiveInactiveGeneratedVersions() {
        Date cutoff = Date.from(Instant.now().minus(versionArchiveAfterDays, ChronoUnit.DAYS));
        List<Strategy> staleStrategies = strategyRepository
            .findByStatusInAndUpdatedAtBefore(List.of("GENERATED"), cutoff);

        if (staleStrategies.isEmpty()) {
            return 0;
        }

        Set<Long> strategyIds = staleStrategies.stream().map(Strategy::getId).collect(java.util.stream.Collectors.toSet());
        List<StrategyVersion> versions = strategyVersionRepository.findByStrategyIdInAndArchivedFalse(strategyIds.stream().toList());

        if (versions.isEmpty()) {
            return 0;
        }

        for (StrategyVersion version : versions) {
            version.setArchived(Boolean.TRUE);
        }

        strategyVersionRepository.saveAll(versions);
        return versions.size();
    }
}