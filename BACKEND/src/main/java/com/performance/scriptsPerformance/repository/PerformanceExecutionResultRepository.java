package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceExecutionResult;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PerformanceExecutionResultRepository extends JpaRepository<PerformanceExecutionResult, String> {

    @Query("SELECT r FROM PerformanceExecutionResult r WHERE r.executionId = :executionId ORDER BY r.stepOrder ASC")
    List<PerformanceExecutionResult> findByExecutionIdOrderByStepOrder(@Param("executionId") String executionId);

    @Query("SELECT r FROM PerformanceExecutionResult r WHERE r.executionId = :executionId AND r.isSuccess = false")
    List<PerformanceExecutionResult> findFailedResultsByExecutionId(@Param("executionId") String executionId);

    @Query("SELECT COUNT(r) FROM PerformanceExecutionResult r WHERE r.executionId = :executionId")
    long countByExecutionId(@Param("executionId") String executionId);

    @Query("SELECT COUNT(r) FROM PerformanceExecutionResult r WHERE r.executionId = :executionId AND r.isSuccess = false")
    long countFailedResultsByExecutionId(@Param("executionId") String executionId);

    @Query("SELECT AVG(r.responseTimeMs) FROM PerformanceExecutionResult r WHERE r.executionId = :executionId AND r.responseTimeMs IS NOT NULL")
    Long calculateAverageResponseTime(@Param("executionId") String executionId);
}
