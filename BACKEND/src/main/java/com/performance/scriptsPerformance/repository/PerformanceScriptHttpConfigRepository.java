package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceScriptHttpConfig;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PerformanceScriptHttpConfigRepository extends JpaRepository<PerformanceScriptHttpConfig, String> {

    @Query("SELECT c FROM PerformanceScriptHttpConfig c WHERE c.scriptId = :scriptId")
    Optional<PerformanceScriptHttpConfig> findByScriptId(@Param("scriptId") String scriptId);

    @Query("SELECT c FROM PerformanceScriptHttpConfig c WHERE c.organizationId = :organizationId AND c.scriptId = :scriptId")
    Optional<PerformanceScriptHttpConfig> findByOrganizationIdAndScriptId(@Param("organizationId") String organizationId, @Param("scriptId") String scriptId);

    @Query("SELECT CASE WHEN COUNT(c) > 0 THEN true ELSE false END FROM PerformanceScriptHttpConfig c WHERE c.scriptId = :scriptId")
    boolean existsByScriptId(@Param("scriptId") String scriptId);
}
