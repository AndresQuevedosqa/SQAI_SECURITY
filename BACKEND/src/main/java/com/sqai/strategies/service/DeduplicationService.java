package com.sqai.strategies.service;

import com.sqai.strategies.model.KnowledgeChunk;
import org.springframework.stereotype.Service;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Servicio utilitario para deduplicación de listas y colecciones.
 * Centraliza la lógica de eliminación de duplicados para uso transversal.
 */
@Service
public class DeduplicationService {
    /**
     * Elimina duplicados preservando el orden original.
     * @param input Lista de entrada
     * @param <T> Tipo de elemento
     * @return Lista sin duplicados
     */
    public <T> List<T> deduplicate(List<T> input) {
        if (input == null) return null;
        return input.stream().distinct().collect(Collectors.toList());
    }

    /**
     * Elimina duplicados de cualquier colección.
     * @param input Colección de entrada
     * @param <T> Tipo de elemento
     * @return Set sin duplicados
     */
    public <T> Set<T> deduplicate(Collection<T> input) {
        if (input == null) return null;
        return new LinkedHashSet<>(input);
    }

    /**
     * Deduplica KnowledgeChunks por chunkId (preserva el primero encontrado).
     */
    public List<KnowledgeChunk> deduplicateByChunkId(List<KnowledgeChunk> chunks) {
        if (chunks == null) return null;
        Map<String, KnowledgeChunk> map = new LinkedHashMap<>();
        for (KnowledgeChunk chunk : chunks) {
            if (chunk != null && chunk.getChunkId() != null && !map.containsKey(chunk.getChunkId())) {
                map.put(chunk.getChunkId(), chunk);
            }
        }
        return new ArrayList<>(map.values());
    }

    /**
     * Deduplica KnowledgeChunks por similitud de embedding (umbral configurable).
     * Si dos embeddings tienen similitud coseno > threshold, solo se conserva el primero.
     */
    public List<KnowledgeChunk> deduplicateByEmbedding(List<KnowledgeChunk> chunks, double threshold) {
        if (chunks == null) return null;
        List<KnowledgeChunk> result = new ArrayList<>();
        for (KnowledgeChunk chunk : chunks) {
            boolean isDuplicate = false;
            for (KnowledgeChunk existing : result) {
                if (chunk != null && existing != null && chunk.getEmbedding() != null && existing.getEmbedding() != null) {
                    double sim = cosineSimilarity(chunk.getEmbedding(), existing.getEmbedding());
                    if (sim > threshold) {
                        isDuplicate = true;
                        break;
                    }
                }
            }
            if (!isDuplicate) result.add(chunk);
        }
        return result;
    }

    /**
     * B-29: deduplica una lista por título, excluyendo además los títulos ya existentes.
     * Preserva el primer elemento con cada título (case-insensitive).
     */
    public <T> List<T> deduplicateByTitle(List<T> input, Function<T, String> titleExtractor,
                                          List<String> existingTitles) {
        if (input == null) return List.of();
        Set<String> seen = new LinkedHashSet<>();
        if (existingTitles != null) {
            existingTitles.stream()
                .filter(Objects::nonNull)
                .map(String::toLowerCase)
                .forEach(seen::add);
        }
        List<T> result = new ArrayList<>();
        for (T item : input) {
            String title = titleExtractor.apply(item);
            String key = title != null ? title.toLowerCase() : "";
            if (seen.add(key)) result.add(item);
        }
        return result;
    }

    /**
     * Calcula la similitud coseno entre dos vectores.
     */
    private double cosineSimilarity(float[] a, float[] b) {
        if (a.length != b.length) return 0.0;
        double dot = 0.0, normA = 0.0, normB = 0.0;
        for (int i = 0; i < a.length; i++) {
            dot += a[i] * b[i];
            normA += a[i] * a[i];
            normB += b[i] * b[i];
        }
        if (normA == 0 || normB == 0) return 0.0;
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
