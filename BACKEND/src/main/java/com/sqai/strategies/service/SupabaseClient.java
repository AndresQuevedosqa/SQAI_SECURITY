package com.sqai.strategies.service;

import java.util.List;
import com.sqai.strategies.model.KnowledgeChunk;

public interface SupabaseClient {
    void upsertChunks(List<KnowledgeChunk> chunks);
    void markChunksObsolete(List<String> chunkIds, String orgId);
    void markChunksInconsistent(List<String> chunkIds, String orgId);
    List<KnowledgeChunk> searchSimilar(float[] queryEmb, String orgId, String clientId, String productId, String moduleId, int topK);
    List<KnowledgeChunk> listChunksByOrg(String orgId, int topK);
}
