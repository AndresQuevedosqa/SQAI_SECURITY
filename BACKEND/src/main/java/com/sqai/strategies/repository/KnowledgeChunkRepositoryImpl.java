package com.sqai.strategies.repository;

import com.sqai.strategies.model.KnowledgeChunk;
import org.springframework.stereotype.Repository;

import java.util.Collections;
import java.util.List;

/**
 * Implementación local de KnowledgeChunkRepository.
 * Los chunks canónicos residen en Supabase pgvector; este repositorio sirve como fallback local.
 */
@Repository
public class KnowledgeChunkRepositoryImpl implements KnowledgeChunkRepository {

    @Override
    public List<KnowledgeChunk> findByOrgIdAndClientIdAndProductIdAndModuleId(Long orgId, Long clientId, Long productId, Long moduleId) {
        return Collections.emptyList();
    }
}
