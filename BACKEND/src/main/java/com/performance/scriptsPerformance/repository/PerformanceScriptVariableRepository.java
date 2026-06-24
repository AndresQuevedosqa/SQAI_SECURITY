package com.performance.scriptsPerformance.repository;

import com.performance.scriptsPerformance.entity.PerformanceScriptVariable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PerformanceScriptVariableRepository extends JpaRepository<PerformanceScriptVariable, String> {

    List<PerformanceScriptVariable> findByScriptIdAndOrganizationIdOrderByCreatedAtAsc(String scriptId, String organizationId);

    List<PerformanceScriptVariable> findByScriptIdAndStepIdAndOrganizationIdOrderByCreatedAtAsc(String scriptId, String stepId, String organizationId);

    Optional<PerformanceScriptVariable> findByIdAndOrganizationId(String id, String organizationId);

    boolean existsByScriptIdAndStepIdAndKeyAndOrganizationId(String scriptId, String stepId, String key, String organizationId);

    boolean existsByScriptIdAndStepIdIsNullAndKeyAndOrganizationId(String scriptId, String key, String organizationId);
}
