package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceExecutionJmeterExport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PerformanceExecutionJmeterExportRepository extends JpaRepository<PerformanceExecutionJmeterExport, String> {

    @Query("SELECT e FROM PerformanceExecutionJmeterExport e WHERE e.executionId = :executionId")
    List<PerformanceExecutionJmeterExport> findByExecutionId(@Param("executionId") String executionId);

    @Query("SELECT e FROM PerformanceExecutionJmeterExport e WHERE e.executionId = :executionId ORDER BY e.createdAt DESC LIMIT 1")
    Optional<PerformanceExecutionJmeterExport> findLatestByExecutionId(@Param("executionId") String executionId);

    @Query("SELECT e FROM PerformanceExecutionJmeterExport e WHERE e.organizationId = :organizationId AND e.createdAt >= :since ORDER BY e.createdAt DESC")
    List<PerformanceExecutionJmeterExport> findByOrganizationIdAndCreatedAfter(@Param("organizationId") String organizationId, @Param("since") LocalDateTime since);

    @Query("SELECT COUNT(e) FROM PerformanceExecutionJmeterExport e WHERE e.executionId = :executionId")
    long countByExecutionId(@Param("executionId") String executionId);
}
