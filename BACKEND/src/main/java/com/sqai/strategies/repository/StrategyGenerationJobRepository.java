package com.sqai.strategies.repository;

import com.sqai.strategies.entity.StrategyGenerationJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.Date;

public interface StrategyGenerationJobRepository extends JpaRepository<StrategyGenerationJob, String> {
    Optional<StrategyGenerationJob> findByIdAndCreatedBy(String id, String createdBy);
    List<StrategyGenerationJob> findByStatusInAndCreatedAtBefore(List<String> statuses, Date createdAt);
}