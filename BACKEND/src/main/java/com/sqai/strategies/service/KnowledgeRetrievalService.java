package com.sqai.strategies.service;

import com.sqai.strategies.model.KnowledgeChunk;
import java.util.List;

/**
 * Servicio para recuperación de chunks de conocimiento desde Supabase y/o repositorios locales.
 * Depende de SupabaseClient y KnowledgeChunkRepository.
 */
public interface KnowledgeRetrievalService {
    /**
     * Recupera los chunks relevantes para un análisis de riesgo dado el contexto y el input.
     * @param orgId Organización
     * @param clientId Cliente
     * @param productId Producto
     * @param moduleId Módulo
     * @param query Texto o embedding para búsqueda semántica
     * @param topK Número máximo de resultados
     * @return Lista de KnowledgeChunk relevantes
     */
    List<KnowledgeChunk> retrieveRelevantChunks(Long orgId, Long clientId, Long productId, Long moduleId, String query, int topK);
}
