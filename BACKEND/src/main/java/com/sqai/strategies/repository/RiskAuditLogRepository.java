package com.sqai.strategies.repository;

import com.sqai.strategies.entity.RiskAuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RiskAuditLogRepository extends JpaRepository<RiskAuditLog, Long> {
}
