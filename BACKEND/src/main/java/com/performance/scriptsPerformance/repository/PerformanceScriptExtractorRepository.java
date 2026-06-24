package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceScriptExtractor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PerformanceScriptExtractorRepository extends JpaRepository<PerformanceScriptExtractor, String> {

    @Query("SELECT e FROM PerformanceScriptExtractor e WHERE e.scriptId = :scriptId AND e.deletedAt IS NULL")
    List<PerformanceScriptExtractor> findByScriptId(@Param("scriptId") String scriptId);

    @Query("SELECT e FROM PerformanceScriptExtractor e WHERE e.sourceStepId = :sourceStepId AND e.deletedAt IS NULL")
    List<PerformanceScriptExtractor> findBySourceStepId(@Param("sourceStepId") String sourceStepId);

    @Query("SELECT e FROM PerformanceScriptExtractor e WHERE e.id = :id AND e.deletedAt IS NULL")
    Optional<PerformanceScriptExtractor> findActiveById(@Param("id") String id);
}
