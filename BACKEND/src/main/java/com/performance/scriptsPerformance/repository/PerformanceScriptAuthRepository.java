package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceScriptAuth;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PerformanceScriptAuthRepository extends JpaRepository<PerformanceScriptAuth, String> {

    @Query("SELECT a FROM PerformanceScriptAuth a WHERE a.scriptId = :scriptId")
    Optional<PerformanceScriptAuth> findByScriptId(@Param("scriptId") String scriptId);

    @Query("SELECT a FROM PerformanceScriptAuth a WHERE a.organizationId = :organizationId AND a.scriptId = :scriptId")
    Optional<PerformanceScriptAuth> findByOrganizationIdAndScriptId(@Param("organizationId") String organizationId, @Param("scriptId") String scriptId);

    @Query("SELECT CASE WHEN COUNT(a) > 0 THEN true ELSE false END FROM PerformanceScriptAuth a WHERE a.scriptId = :scriptId")
    boolean existsByScriptId(@Param("scriptId") String scriptId);
}
