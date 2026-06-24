package com.sqai.strategies.service;

import com.sqai.strategies.client.SupabaseClient;
import com.sqai.strategies.model.KnowledgeChunk;
import com.sqai.strategies.repository.KnowledgeChunkRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Collections;
import java.util.List;

@Service
public class KnowledgeRetrievalServiceImpl implements KnowledgeRetrievalService {

    private static final Logger logger = LoggerFactory.getLogger(KnowledgeRetrievalServiceImpl.class);

    private final SupabaseClient supabaseClient;
    private final KnowledgeChunkRepository knowledgeChunkRepository;

    @Autowired
    public KnowledgeRetrievalServiceImpl(SupabaseClient supabaseClient, KnowledgeChunkRepository knowledgeChunkRepository) {
        this.supabaseClient = supabaseClient;
        this.knowledgeChunkRepository = knowledgeChunkRepository;
    }

    @Override
    public List<KnowledgeChunk> retrieveRelevantChunks(Long orgId, Long clientId, Long productId, Long moduleId, String query, int topK) {
        try {
            return supabaseClient.searchRelevantChunks(orgId, clientId, productId, moduleId, query, topK);
        } catch (Exception e) {
            // ALT-01: degradación elegante — sin KB el análisis continúa
            logger.warn("Supabase no disponible para retrieval (orgId={}): {}. Retornando lista vacía.", orgId, e.getMessage());
            return Collections.emptyList();
        }
    }
}
