package com.sqai.strategies.repository;

import com.sqai.strategies.entity.Strategy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Date;
import java.util.List;
import java.util.Optional;

public interface StrategyRepository extends JpaRepository<Strategy, Long> {
	List<Strategy> findAllByOrgIdOrderByUpdatedAtDesc(String orgId);
	Optional<Strategy> findByIdAndOrgId(Long id, String orgId);
	List<Strategy> findByStatusAndUpdatedAtBefore(String status, Date updatedAt);
	List<Strategy> findByStatusInAndUpdatedAtBefore(List<String> statuses, Date updatedAt);
}
