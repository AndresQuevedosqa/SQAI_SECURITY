package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceSecretJpa;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PerformanceSecretRepository extends JpaRepository<PerformanceSecretJpa, String> {

    @Query("SELECT s FROM PerformanceSecretJpa s WHERE s.organizationId = :organizationId AND s.alias = :alias AND s.deletedAt IS NULL")
    Optional<PerformanceSecretJpa> findByOrganizationIdAndAlias(@Param("organizationId") String organizationId, @Param("alias") String alias);

    @Query("SELECT s FROM PerformanceSecretJpa s WHERE s.organizationId = :organizationId AND s.deletedAt IS NULL ORDER BY s.updatedAt DESC")
    Page<PerformanceSecretJpa> findByOrganizationId(@Param("organizationId") String organizationId, Pageable pageable);

    @Query("SELECT s FROM PerformanceSecretJpa s WHERE s.organizationId = :organizationId AND s.deletedAt IS NULL ORDER BY s.updatedAt DESC")
    List<PerformanceSecretJpa> findByOrganizationId(@Param("organizationId") String organizationId);

    @Query("SELECT s FROM PerformanceSecretJpa s WHERE s.organizationId = :organizationId AND s.expiresAt < :expirationDate AND s.deletedAt IS NULL")
    List<PerformanceSecretJpa> findByOrganizationIdAndExpiresAtBefore(@Param("organizationId") String organizationId, @Param("expirationDate") LocalDateTime expirationDate);

    @Query("SELECT s FROM PerformanceSecretJpa s WHERE s.id = :id AND s.deletedAt IS NULL")
    Optional<PerformanceSecretJpa> findActiveById(@Param("id") String id);

    @Query("SELECT COUNT(s) FROM PerformanceSecretJpa s WHERE s.organizationId = :organizationId AND s.deletedAt IS NULL")
    long countActiveSecretsByOrganizationId(@Param("organizationId") String organizationId);
}
