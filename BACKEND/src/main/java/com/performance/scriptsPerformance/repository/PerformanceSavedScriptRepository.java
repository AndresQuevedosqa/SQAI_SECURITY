package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceSavedScript;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PerformanceSavedScriptRepository extends JpaRepository<PerformanceSavedScript, String> {

    Page<PerformanceSavedScript> findByOrganizationIdOrderByCreatedAtDesc(String organizationId, Pageable pageable);

  PerformanceSavedScript findTopByScriptIdAndOrganizationIdOrderByCreatedAtDesc(String scriptId, String organizationId);

    @Query("""
        SELECT ss FROM PerformanceSavedScript ss
        LEFT JOIN PerformanceScript s ON s.id = ss.scriptId
        WHERE ss.organizationId = :organizationId
          AND (:name IS NULL OR (s IS NOT NULL AND LOWER(s.name) LIKE LOWER(CONCAT('%', :name, '%'))))
          AND (:scriptType IS NULL OR (s IS NOT NULL AND LOWER(s.scriptType) = LOWER(:scriptType)))
        ORDER BY ss.createdAt DESC
        """)
    Page<PerformanceSavedScript> findByOrganizationIdWithFilters(@Param("organizationId") String organizationId,
                                                                  @Param("name") String name,
                                                                  @Param("scriptType") String scriptType,
                                                                  Pageable pageable);
}
