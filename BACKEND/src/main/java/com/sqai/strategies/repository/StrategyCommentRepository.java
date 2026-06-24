package com.sqai.strategies.repository;

import com.sqai.strategies.entity.StrategyComment;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface StrategyCommentRepository extends JpaRepository<StrategyComment, Long> {
    List<StrategyComment> findByStrategyIdOrderByCreatedAtAsc(Long strategyId);
}
