package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.performance.scriptsPerformance.enums.ScriptStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PerformanceScriptRepository extends JpaRepository<PerformanceScript, String> {

    @Query("SELECT s FROM PerformanceScript s WHERE s.organizationId = :organizationId AND s.name = :name AND s.deletedAt IS NULL")
    Optional<PerformanceScript> findByOrganizationIdAndName(@Param("organizationId") String organizationId, @Param("name") String name);

        @Query("""
                        SELECT COUNT(s) > 0
                        FROM PerformanceScript s
                        WHERE s.organizationId = :organizationId
                            AND s.deletedAt IS NULL
                            AND LOWER(TRIM(s.name)) = LOWER(TRIM(:name))
                        """)
        boolean existsActiveByOrganizationAndNormalizedName(@Param("organizationId") String organizationId,
                                                                                                                 @Param("name") String name);

        @Query("""
                        SELECT COUNT(s) > 0
                        FROM PerformanceScript s
                        WHERE s.organizationId = :organizationId
                            AND s.deletedAt IS NULL
                            AND s.id <> :scriptId
                            AND LOWER(TRIM(s.name)) = LOWER(TRIM(:name))
                        """)
        boolean existsAnotherActiveByOrganizationAndNormalizedName(@Param("organizationId") String organizationId,
                                                                                                                                @Param("scriptId") String scriptId,
                                                                                                                                @Param("name") String name);

    @Query("SELECT s FROM PerformanceScript s WHERE s.organizationId = :organizationId AND s.status = :status AND s.deletedAt IS NULL ORDER BY s.updatedAt DESC")
    Page<PerformanceScript> findByOrganizationIdAndStatus(@Param("organizationId") String organizationId, @Param("status") ScriptStatus status, Pageable pageable);

    @Query("SELECT s FROM PerformanceScript s WHERE s.organizationId = :organizationId AND s.collectionId = :collectionId AND s.deletedAt IS NULL")
    List<PerformanceScript> findByOrganizationIdAndCollectionId(@Param("organizationId") String organizationId, @Param("collectionId") String collectionId);

    @Query("SELECT s FROM PerformanceScript s WHERE s.id = :id AND s.deletedAt IS NULL")
    Optional<PerformanceScript> findActiveById(@Param("id") String id);

    @Query("SELECT s FROM PerformanceScript s WHERE s.organizationId = :organizationId AND s.deletedAt IS NULL ORDER BY s.updatedAt DESC")
    Page<PerformanceScript> findActiveScriptsByOrganizationId(@Param("organizationId") String organizationId, Pageable pageable);

        @Query("""
                SELECT s FROM PerformanceScript s
                WHERE s.organizationId = :organizationId
                    AND s.deletedAt IS NULL
                    AND (:name IS NULL OR LOWER(s.name) LIKE LOWER(CONCAT('%', :name, '%')))
                    AND (:scriptType IS NULL OR LOWER(s.scriptType) = LOWER(:scriptType))
                ORDER BY s.updatedAt DESC
                """)
        Page<PerformanceScript> findActiveScriptsByOrganizationIdWithFilters(@Param("organizationId") String organizationId,
                                                                                                                                                    @Param("name") String name,
                                                                                                                                                    @Param("scriptType") String scriptType,
                                                                                                                                                    Pageable pageable);

    @Query("SELECT COUNT(s) FROM PerformanceScript s WHERE s.organizationId = :organizationId AND s.status = :status AND s.deletedAt IS NULL")
    long countByOrganizationIdAndStatus(@Param("organizationId") String organizationId, @Param("status") ScriptStatus status);
}
