package com.sqai.strategies.repository;

import com.sqai.strategies.entity.RiskItem;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface RiskItemRepository extends JpaRepository<RiskItem, Long> {
    List<RiskItem> findByAnalysisId(Long analysisId);
}
