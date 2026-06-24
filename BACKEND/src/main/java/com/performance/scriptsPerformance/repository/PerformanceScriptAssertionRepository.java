package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceScriptAssertion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PerformanceScriptAssertionRepository extends JpaRepository<PerformanceScriptAssertion, String> {

    @Query("SELECT a FROM PerformanceScriptAssertion a WHERE a.scriptId = :scriptId AND a.deletedAt IS NULL")
    List<PerformanceScriptAssertion> findByScriptId(@Param("scriptId") String scriptId);

    @Query("SELECT a FROM PerformanceScriptAssertion a WHERE a.sourceStepId = :sourceStepId AND a.deletedAt IS NULL")
    List<PerformanceScriptAssertion> findBySourceStepId(@Param("sourceStepId") String sourceStepId);

    @Query("SELECT a FROM PerformanceScriptAssertion a WHERE a.id = :id AND a.deletedAt IS NULL")
    Optional<PerformanceScriptAssertion> findActiveById(@Param("id") String id);
}
