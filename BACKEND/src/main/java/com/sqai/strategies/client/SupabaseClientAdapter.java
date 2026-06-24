package com.sqai.strategies.client;

import com.sqai.strategies.model.KnowledgeChunk;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

/**
 * Adaptador que implementa la interfaz de cliente Supabase para recuperación semántica.
 * La integración real requiere generar el embedding del query antes de llamar a searchSimilar.
 */
@Service
public class SupabaseClientAdapter implements SupabaseClient {

    @Override
    public List<KnowledgeChunk> searchRelevantChunks(Long orgId, Long clientId, Long productId, Long moduleId, String query, int topK) {
        // TODO B-28: generar embedding del query y delegar a SupabaseClientImpl.searchSimilar()
        return Collections.emptyList();
    }
}
