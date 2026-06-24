package com.sqai.strategies.jobs;

import com.sqai.strategies.entity.Strategy;
import com.sqai.strategies.entity.StrategyGenerationJob;
import com.sqai.strategies.entity.StrategyVersion;
import com.sqai.strategies.repository.StrategyGenerationJobRepository;
import com.sqai.strategies.repository.StrategyRepository;
import com.sqai.strategies.repository.StrategyVersionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class StrategyMaintenanceJobsTest {

    private StrategyGenerationJobRepository strategyGenerationJobRepository;
    private StrategyVersionRepository strategyVersionRepository;
    private StrategyRepository strategyRepository;

    private StrategyMaintenanceJobs jobs;

    @BeforeEach
    void setUp() {
        strategyGenerationJobRepository = mock(StrategyGenerationJobRepository.class);
        strategyVersionRepository = mock(StrategyVersionRepository.class);
        strategyRepository = mock(StrategyRepository.class);

        jobs = new StrategyMaintenanceJobs(
            strategyGenerationJobRepository,
            strategyVersionRepository,
            strategyRepository
        );

        ReflectionTestUtils.setField(jobs, "jobExpireAfterMinutes", 10);
        ReflectionTestUtils.setField(jobs, "versionArchiveAfterDays", 90);
    }

    @Test
    void expireStaleGenerationJobs_marksQueuedAndRunningAsExpired() {
        StrategyGenerationJob queued = new StrategyGenerationJob();
        queued.setId("job-queued");
        queued.setStatus("QUEUED");
        queued.setCreatedAt(new Date(System.currentTimeMillis() - 60L * 60 * 1000));

        StrategyGenerationJob running = new StrategyGenerationJob();
        running.setId("job-running");
        running.setStatus("RUNNING");
        running.setCreatedAt(new Date(System.currentTimeMillis() - 60L * 60 * 1000));

        when(strategyGenerationJobRepository.findByStatusInAndCreatedAtBefore(anyList(), any(Date.class)))
            .thenReturn(List.of(queued, running));

        int updated = jobs.expireStaleGenerationJobs();

        assertThat(updated).isEqualTo(2);
        assertThat(queued.getStatus()).isEqualTo("EXPIRED");
        assertThat(running.getStatus()).isEqualTo("EXPIRED");
        assertThat(queued.getCompletedAt()).isNotNull();
        assertThat(running.getCompletedAt()).isNotNull();
        verify(strategyGenerationJobRepository, times(1)).saveAll(anyList());
    }

    @Test
    void archiveInactiveGeneratedVersions_archivesOnlyMatchingVersions() {
        Strategy generatedA = new Strategy();
        generatedA.setId(10L);
        generatedA.setStatus("GENERATED");

        Strategy generatedB = new Strategy();
        generatedB.setId(11L);
        generatedB.setStatus("GENERATED");

        StrategyVersion versionA = new StrategyVersion();
        versionA.setId(100L);
        versionA.setStrategyId(10L);
        versionA.setArchived(Boolean.FALSE);

        StrategyVersion versionB = new StrategyVersion();
        versionB.setId(101L);
        versionB.setStrategyId(11L);
        versionB.setArchived(Boolean.FALSE);

        when(strategyRepository.findByStatusInAndUpdatedAtBefore(anyList(), any(Date.class)))
            .thenReturn(List.of(generatedA, generatedB));
        when(strategyVersionRepository.findByStrategyIdInAndArchivedFalse(anyList()))
            .thenReturn(List.of(versionA, versionB));

        int archived = jobs.archiveInactiveGeneratedVersions();

        assertThat(archived).isEqualTo(2);
        assertThat(versionA.getArchived()).isTrue();
        assertThat(versionB.getArchived()).isTrue();
        verify(strategyVersionRepository, times(1)).saveAll(anyList());
    }
}
