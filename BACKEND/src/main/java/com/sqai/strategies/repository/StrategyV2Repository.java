package com.sqai.strategies.repository;

import com.sqai.strategies.entity.StrategyV2;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface StrategyV2Repository extends JpaRepository<StrategyV2, Long> {
}
