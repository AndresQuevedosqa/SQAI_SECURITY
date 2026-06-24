package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceScriptStep;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PerformanceScriptStepRepository extends JpaRepository<PerformanceScriptStep, String> {

    @Query("SELECT s FROM PerformanceScriptStep s WHERE s.scriptId = :scriptId AND s.deletedAt IS NULL ORDER BY s.stepOrder ASC")
    List<PerformanceScriptStep> findByScriptIdOrderByStepOrder(@Param("scriptId") String scriptId);

    @Query("SELECT s FROM PerformanceScriptStep s WHERE s.organizationId = :organizationId AND s.scriptId = :scriptId AND s.enabled = true AND s.deletedAt IS NULL ORDER BY s.stepOrder ASC")
    List<PerformanceScriptStep> findEnabledStepsByScriptId(@Param("organizationId") String organizationId, @Param("scriptId") String scriptId);

    @Query("SELECT s FROM PerformanceScriptStep s WHERE s.id = :id AND s.deletedAt IS NULL")
    Optional<PerformanceScriptStep> findActiveById(@Param("id") String id);

    @Query("SELECT MAX(s.stepOrder) FROM PerformanceScriptStep s WHERE s.scriptId = :scriptId AND s.deletedAt IS NULL")
    Optional<Integer> findMaxStepOrderByScriptId(@Param("scriptId") String scriptId);

    @Query("SELECT COUNT(s) FROM PerformanceScriptStep s WHERE s.scriptId = :scriptId AND s.deletedAt IS NULL")
    long countByScriptId(@Param("scriptId") String scriptId);
}
