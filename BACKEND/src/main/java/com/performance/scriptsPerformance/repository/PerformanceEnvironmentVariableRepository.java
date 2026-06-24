package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceEnvironmentVariable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PerformanceEnvironmentVariableRepository extends JpaRepository<PerformanceEnvironmentVariable, String> {

    @Query("SELECT v FROM PerformanceEnvironmentVariable v WHERE v.environmentId = :environmentId AND v.deletedAt IS NULL")
    List<PerformanceEnvironmentVariable> findByEnvironmentId(@Param("environmentId") String environmentId);

    @Query("SELECT v FROM PerformanceEnvironmentVariable v WHERE v.environmentId = :environmentId AND v.variableName = :variableName AND v.deletedAt IS NULL")
    Optional<PerformanceEnvironmentVariable> findByEnvironmentIdAndVariableName(@Param("environmentId") String environmentId, @Param("variableName") String variableName);

    @Query("SELECT v FROM PerformanceEnvironmentVariable v WHERE v.organizationId = :organizationId AND v.environmentId = :environmentId AND v.isSecret = false AND v.deletedAt IS NULL")
    List<PerformanceEnvironmentVariable> findNonSecretVariablesByEnvironmentId(@Param("organizationId") String organizationId, @Param("environmentId") String environmentId);

    @Query("SELECT COUNT(v) FROM PerformanceEnvironmentVariable v WHERE v.environmentId = :environmentId AND v.deletedAt IS NULL")
    long countByEnvironmentId(@Param("environmentId") String environmentId);
}
