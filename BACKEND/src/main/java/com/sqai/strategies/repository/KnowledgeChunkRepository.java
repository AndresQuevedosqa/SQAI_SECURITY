package com.sqai.strategies.repository;

import com.sqai.strategies.model.KnowledgeChunk;
import java.util.List;

public interface KnowledgeChunkRepository {
    List<KnowledgeChunk> findByOrgIdAndClientIdAndProductIdAndModuleId(Long orgId, Long clientId, Long productId, Long moduleId);
}
