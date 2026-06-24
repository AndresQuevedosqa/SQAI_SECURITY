package com.sqai.strategies.service;

import com.sqai.strategies.model.KnowledgeChunk;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class DeduplicationServiceTest {
    DeduplicationService service = new DeduplicationService();

    @Test
    void testDeduplicateByChunkId() {
        KnowledgeChunk a = new KnowledgeChunk("id1", "A", new float[]{1, 0}, null);
        KnowledgeChunk b = new KnowledgeChunk("id2", "B", new float[]{0, 1}, null);
        KnowledgeChunk c = new KnowledgeChunk("id1", "C", new float[]{1, 1}, null); // Duplicado por chunkId
        List<KnowledgeChunk> input = Arrays.asList(a, b, c);
        List<KnowledgeChunk> deduped = service.deduplicateByChunkId(input);
        assertEquals(2, deduped.size());
        assertEquals("id1", deduped.get(0).getChunkId());
        assertEquals("id2", deduped.get(1).getChunkId());
        assertEquals("A", deduped.get(0).getContent()); // Preserva el primero
    }

    @Test
    void testDeduplicateByEmbedding() {
        KnowledgeChunk a = new KnowledgeChunk("id1", "A", new float[]{1, 0}, null);
        KnowledgeChunk b = new KnowledgeChunk("id2", "B", new float[]{0.99f, 0.01f}, null); // Muy similar a 'a'
        KnowledgeChunk c = new KnowledgeChunk("id3", "C", new float[]{0, 1}, null);
        List<KnowledgeChunk> input = Arrays.asList(a, b, c);
        List<KnowledgeChunk> deduped = service.deduplicateByEmbedding(input, 0.98); // threshold alto
        assertEquals(2, deduped.size());
        Set<String> ids = new HashSet<>();
        for (KnowledgeChunk k : deduped) ids.add(k.getChunkId());
        assertTrue(ids.contains("id1"));
        assertTrue(ids.contains("id3"));
    }

    @Test
    void testDeduplicateByEmbeddingNulls() {
        KnowledgeChunk a = new KnowledgeChunk("id1", "A", null, null);
        KnowledgeChunk b = new KnowledgeChunk("id2", "B", null, null);
        List<KnowledgeChunk> input = Arrays.asList(a, b);
        List<KnowledgeChunk> deduped = service.deduplicateByEmbedding(input, 0.9);
        assertEquals(2, deduped.size());
    }
}
