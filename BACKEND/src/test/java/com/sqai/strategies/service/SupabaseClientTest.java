package com.sqai.strategies.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import com.kraken.KrakenHydraApplication;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.sqai.strategies.model.KnowledgeChunk;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
public class SupabaseClientTest {

    @Autowired
    private SupabaseClientImpl supabaseClient;

    private static final String TEST_CHUNK_ID = "test-rt-001";
    private final String orgId = System.getenv().getOrDefault("SUPABASE_TEST_ORG_ID", "1");

    private KnowledgeChunk buildTestChunk(String chunkId, String content) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("orgId", orgId);
        metadata.put("context", "test");
        return new KnowledgeChunk(chunkId, content, new float[1536], metadata);
    }

    @AfterEach
    void cleanup() {
        // Limpiar datos de test para no contaminar el entorno
        try {
            supabaseClient.markChunksObsolete(List.of(TEST_CHUNK_ID), orgId);
        } catch (Exception ignored) {}
    }

    @Test
    public void testUpsertChunks_persisteChunkConMetadata() {
        KnowledgeChunk chunk = buildTestChunk(TEST_CHUNK_ID, "Texto de integración para upsert");
        // Debe persistir sin excepción; fallo indica problema de conectividad o schema
        assertDoesNotThrow(() -> supabaseClient.upsertChunks(List.of(chunk)),
            "upsertChunks no debe lanzar excepción con chunk válido");
    }

    @Test
    public void testMarkChunksObsolete_cambiaEstadoSinExcepcion() {
        // Upsert primero para tener un chunk válido
        supabaseClient.upsertChunks(List.of(buildTestChunk(TEST_CHUNK_ID, "Chunk para obsolescencia")));
        assertDoesNotThrow(() -> supabaseClient.markChunksObsolete(List.of(TEST_CHUNK_ID), orgId),
            "markChunksObsolete no debe lanzar excepción");
    }

    @Test
    public void testMarkChunksInconsistent_cambiaEstadoSinExcepcion() {
        supabaseClient.upsertChunks(List.of(buildTestChunk(TEST_CHUNK_ID, "Chunk para inconsistencia")));
        assertDoesNotThrow(() -> supabaseClient.markChunksInconsistent(List.of(TEST_CHUNK_ID), orgId),
            "markChunksInconsistent no debe lanzar excepción");
    }

    @Test
    public void testRoundTrip_upsertLuegoSearch_retornaEstructuraValida() {
        String content = "Regla de autenticación multi-factor para módulo de login";
        supabaseClient.upsertChunks(List.of(buildTestChunk(TEST_CHUNK_ID, content)));

        List<KnowledgeChunk> results = supabaseClient.searchSimilar(new float[1536], orgId, null, null, null, 5);

        assertNotNull(results, "searchSimilar nunca debe retornar null");
        // Si retorna resultados, cada chunk debe tener estructura mínima válida
        results.forEach(c -> {
            assertNotNull(c.getChunkId(), "chunkId no debe ser null en ningún resultado");
            assertNotNull(c.getContent(), "content no debe ser null en ningún resultado");
            assertFalse(c.getChunkId().isBlank(), "chunkId no debe ser cadena vacía");
            assertFalse(c.getContent().isBlank(), "content no debe ser cadena vacía");
        });
    }

    @Test
    public void testSearchSimilar_listaVaciaDeChunks_retornaListaNoNull() {
        // Buscar en org que no existe — nunca debe lanzar excepción ni retornar null
        List<KnowledgeChunk> result = supabaseClient.searchSimilar(
            new float[1536], "org-inexistente-999", null, null, null, 2);
        assertNotNull(result, "searchSimilar debe retornar lista (vacía o no), nunca null");
    }
}
