package com.sqai.strategies.repository;

import com.sqai.strategies.entity.StrategyAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Date;
import java.util.List;

public interface StrategyAuditRepository extends JpaRepository<StrategyAudit, Long> {
    List<StrategyAudit> findByStrategyIdOrderByTimestampDesc(Long strategyId);
    boolean existsByStrategyIdAndActionAndTimestampAfter(Long strategyId, String action, Date timestamp);
}
