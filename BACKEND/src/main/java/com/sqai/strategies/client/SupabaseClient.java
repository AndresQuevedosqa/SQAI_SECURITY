package com.sqai.strategies.client;

import com.sqai.strategies.model.KnowledgeChunk;
import java.util.List;

public interface SupabaseClient {
    List<KnowledgeChunk> searchRelevantChunks(Long orgId, Long clientId, Long productId, Long moduleId, String query, int topK);
}
