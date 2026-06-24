package com.sqai.strategies.repository;

import com.sqai.strategies.entity.StrategyVersion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface StrategyVersionRepository extends JpaRepository<StrategyVersion, Long> {
    List<StrategyVersion> findByStrategyIdAndOrgIdOrderByVersionDesc(Long strategyId, String orgId);
    List<StrategyVersion> findByStrategyIdAndOrgIdAndArchivedFalseOrderByVersionDesc(Long strategyId, String orgId);
    Optional<StrategyVersion> findByStrategyIdAndVersionAndOrgId(Long strategyId, Integer version, String orgId);
    List<StrategyVersion> findByStrategyIdInAndArchivedFalse(List<Long> strategyIds);
    List<StrategyVersion> findByStrategyIdOrderByVersionDesc(Long strategyId);
    List<StrategyVersion> findByStrategyIdAndArchivedFalseOrderByVersionDesc(Long strategyId);
    Optional<StrategyVersion> findByStrategyIdAndVersion(Long strategyId, Integer version);
}
