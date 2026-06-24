package com.sqai.strategies.repository;

import com.sqai.strategies.entity.RiskAnalysis;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface RiskAnalysisRepository extends JpaRepository<RiskAnalysis, Long> {
	List<RiskAnalysis> findByStatusAndCreatedAtBefore(String status, LocalDateTime before);
	Page<RiskAnalysis> findByOrgId(Long orgId, Pageable pageable);
	Page<RiskAnalysis> findByOrgIdAndStatus(Long orgId, String status, Pageable pageable);
}
