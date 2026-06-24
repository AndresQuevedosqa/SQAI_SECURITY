package com.kraken.repositories;

import com.kraken.models.SelfHealingExecution;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SelfHealingExecutionRepository extends JpaRepository<SelfHealingExecution, String> {

    List<SelfHealingExecution> findByTestAutomationExecutionIdOrderByExecutedAtDesc(String testAutomationExecutionId);

    List<SelfHealingExecution> findByExecutionIdOrderByExecutedAtDesc(String executionId);

    List<SelfHealingExecution> findByUserIdOrderByExecutedAtDesc(String userId);
}
