package com.sqai.strategies.service;

import com.sqai.strategies.model.KnowledgeChunk;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class KnowledgeRetrievalServiceImplTest {

    @Mock com.sqai.strategies.client.SupabaseClient supabaseClient;
    @Mock com.sqai.strategies.repository.KnowledgeChunkRepository repo;

    KnowledgeRetrievalServiceImpl service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new KnowledgeRetrievalServiceImpl(supabaseClient, repo);
    }

    @Test
    void retrieveRelevantChunks_delegaParametrosExactosASupabase() {
        KnowledgeChunk chunk = new KnowledgeChunk();
        chunk.setOrgId(1L);
        chunk.setContent("Regla de autenticación");
        when(supabaseClient.searchRelevantChunks(1L, 2L, 3L, 4L, "login query", 5))
            .thenReturn(List.of(chunk));

        List<KnowledgeChunk> result = service.retrieveRelevantChunks(1L, 2L, 3L, 4L, "login query", 5);

        assertEquals(1, result.size());
        assertSame(chunk, result.get(0));
        // Verificar que los 6 parámetros se delegaron exactamente a Supabase
        verify(supabaseClient).searchRelevantChunks(1L, 2L, 3L, 4L, "login query", 5);
        verifyNoInteractions(repo);
    }

    @Test
    void retrieveRelevantChunks_supabaseFalla_retornaListaVaciaSinPropagar() {
        // ALT-01: Supabase no disponible → degradación elegante, no excepción
        when(supabaseClient.searchRelevantChunks(any(), any(), any(), any(), any(), anyInt()))
            .thenThrow(new RuntimeException("Connection refused to Supabase"));

        List<KnowledgeChunk> result = service.retrieveRelevantChunks(1L, 2L, 3L, 4L, "query", 5);

        assertTrue(result.isEmpty(), "Debe retornar lista vacía cuando Supabase no está disponible");
        // El repositorio local nunca se consulta en este flujo actual
        verifyNoInteractions(repo);
    }

    @Test
    void retrieveRelevantChunks_sinResultados_retornaListaVacia() {
        when(supabaseClient.searchRelevantChunks(any(), any(), any(), any(), any(), anyInt()))
            .thenReturn(List.of());

        List<KnowledgeChunk> result = service.retrieveRelevantChunks(1L, 2L, 3L, 4L, "query", 5);

        assertTrue(result.isEmpty());
        verify(supabaseClient).searchRelevantChunks(1L, 2L, 3L, 4L, "query", 5);
    }
}
