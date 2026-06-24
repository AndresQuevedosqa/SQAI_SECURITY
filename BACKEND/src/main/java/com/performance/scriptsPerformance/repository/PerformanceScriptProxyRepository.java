package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceScriptProxy;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PerformanceScriptProxyRepository extends JpaRepository<PerformanceScriptProxy, String> {

    @Query("SELECT p FROM PerformanceScriptProxy p WHERE p.scriptId = :scriptId")
    Optional<PerformanceScriptProxy> findByScriptId(@Param("scriptId") String scriptId);

    @Query("SELECT p FROM PerformanceScriptProxy p WHERE p.organizationId = :organizationId AND p.scriptId = :scriptId")
    Optional<PerformanceScriptProxy> findByOrganizationIdAndScriptId(@Param("organizationId") String organizationId, @Param("scriptId") String scriptId);

    @Query("SELECT CASE WHEN COUNT(p) > 0 THEN true ELSE false END FROM PerformanceScriptProxy p WHERE p.scriptId = :scriptId")
    boolean existsByScriptId(@Param("scriptId") String scriptId);
}
