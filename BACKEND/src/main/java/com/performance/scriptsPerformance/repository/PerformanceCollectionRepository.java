package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceCollection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PerformanceCollectionRepository extends JpaRepository<PerformanceCollection, String> {

    @Query("SELECT c FROM PerformanceCollection c WHERE c.organizationId = :organizationId AND c.deletedAt IS NULL ORDER BY COALESCE(c.sortOrder, 0) ASC")
    List<PerformanceCollection> findByOrganizationIdAndActive(@Param("organizationId") String organizationId);

    @Query("SELECT c FROM PerformanceCollection c WHERE c.organizationId = :organizationId AND c.name = :name AND c.deletedAt IS NULL")
    Optional<PerformanceCollection> findByOrganizationIdAndName(@Param("organizationId") String organizationId, @Param("name") String name);

    @Query("SELECT COUNT(c) FROM PerformanceCollection c WHERE c.organizationId = :organizationId AND c.deletedAt IS NULL")
    long countActiveCollectionsByOrganizationId(@Param("organizationId") String organizationId);
}
