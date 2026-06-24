package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceEnvironment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PerformanceEnvironmentRepository extends JpaRepository<PerformanceEnvironment, String> {

    @Query("SELECT e FROM PerformanceEnvironment e WHERE e.organizationId = :organizationId AND e.collectionId = :collectionId AND e.deletedAt IS NULL")
    List<PerformanceEnvironment> findByOrganizationIdAndCollectionId(@Param("organizationId") String organizationId, @Param("collectionId") String collectionId);

    @Query("SELECT e FROM PerformanceEnvironment e WHERE e.organizationId = :organizationId AND e.name = :name AND e.deletedAt IS NULL")
    Optional<PerformanceEnvironment> findByOrganizationIdAndName(@Param("organizationId") String organizationId, @Param("name") String name);

    @Query("SELECT e FROM PerformanceEnvironment e WHERE e.id = :id AND e.deletedAt IS NULL")
    Optional<PerformanceEnvironment> findActiveById(@Param("id") String id);

    @Query("SELECT COUNT(e) > 0 FROM PerformanceEnvironment e WHERE e.id = :id AND e.organizationId = :organizationId AND e.deletedAt IS NULL")
    boolean existsActiveByIdAndOrganizationId(@Param("id") String id, @Param("organizationId") String organizationId);
}
