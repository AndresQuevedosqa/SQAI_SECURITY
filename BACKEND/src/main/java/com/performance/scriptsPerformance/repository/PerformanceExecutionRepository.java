package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceExecution;
import com.performance.scriptsPerformance.enums.ExecutionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PerformanceExecutionRepository extends JpaRepository<PerformanceExecution, String> {

    @Query("SELECT e FROM PerformanceExecution e WHERE e.scriptId = :scriptId AND e.deletedAt IS NULL ORDER BY e.executionStartedAt DESC")
    Page<PerformanceExecution> findByScriptIdOrderByStartedAtDesc(@Param("scriptId") String scriptId, Pageable pageable);

    @Query("SELECT e FROM PerformanceExecution e WHERE e.scriptId = :scriptId AND e.deletedAt IS NULL ORDER BY e.executionStartedAt DESC")
    List<PerformanceExecution> findByScriptIdOrderByStartedAtDesc(@Param("scriptId") String scriptId);

    @Query("SELECT e FROM PerformanceExecution e WHERE e.scriptId = :scriptId AND e.isSaved = true AND e.deletedAt IS NULL ORDER BY e.executionStartedAt DESC")
    Page<PerformanceExecution> findByScriptIdAndIsSaved(@Param("scriptId") String scriptId, Pageable pageable);

    @Query("SELECT e FROM PerformanceExecution e WHERE e.organizationId = :organizationId AND e.status = :status AND e.deletedAt IS NULL ORDER BY e.executionStartedAt DESC")
    List<PerformanceExecution> findByOrganizationIdAndStatus(@Param("organizationId") String organizationId, @Param("status") ExecutionStatus status);

    @Query("SELECT e FROM PerformanceExecution e WHERE e.id = :id AND e.deletedAt IS NULL")
    Optional<PerformanceExecution> findActiveById(@Param("id") String id);

    @Query("SELECT COUNT(e) FROM PerformanceExecution e WHERE e.scriptId = :scriptId AND e.deletedAt IS NULL")
    long countByScriptId(@Param("scriptId") String scriptId);

    @Query("SELECT e FROM PerformanceExecution e WHERE e.organizationId = :organizationId AND e.deletedAt IS NULL ORDER BY e.executionStartedAt DESC")
    Page<PerformanceExecution> findByOrganizationIdOrderByStartedAtDesc(@Param("organizationId") String organizationId, Pageable pageable);
}
