package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceScriptStepAuth;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PerformanceScriptStepAuthRepository extends JpaRepository<PerformanceScriptStepAuth, String> {

    @Query("SELECT a FROM PerformanceScriptStepAuth a WHERE a.stepId = :stepId")
    Optional<PerformanceScriptStepAuth> findByStepId(@Param("stepId") String stepId);

    @Query("SELECT a FROM PerformanceScriptStepAuth a WHERE a.organizationId = :organizationId AND a.stepId = :stepId")
    Optional<PerformanceScriptStepAuth> findByOrganizationIdAndStepId(@Param("organizationId") String organizationId, @Param("stepId") String stepId);

    @Query("SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END FROM PerformanceScriptStepAuth a WHERE a.stepId = :stepId")
    boolean existsByStepId(@Param("stepId") String stepId);
}
