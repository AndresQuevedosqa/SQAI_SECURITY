package com.sqai.strategies.repository;

import com.sqai.strategies.entity.SuggestedCase;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SuggestedCaseRepository extends JpaRepository<SuggestedCase, Long> {
    List<SuggestedCase> findByAnalysisId(Long analysisId);
}
