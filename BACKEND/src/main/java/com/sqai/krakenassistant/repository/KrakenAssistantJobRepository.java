package com.sqai.krakenassistant.repository;

import com.sqai.krakenassistant.entity.JobStatus;
import com.sqai.krakenassistant.entity.KrakenAssistantJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Repository
public interface KrakenAssistantJobRepository extends JpaRepository<KrakenAssistantJob, String> {

    Optional<KrakenAssistantJob> findByJobIdAndOrganizationId(String jobId, String organizationId);

    List<KrakenAssistantJob> findByStatusAndStartedAtBefore(JobStatus status, Instant cutoff);

    // Jobs encolados pero nunca tomados por el pool (started_at = null)
    List<KrakenAssistantJob> findByStatusAndStartedAtIsNullAndCreatedAtBefore(JobStatus status, Instant cutoff);
}