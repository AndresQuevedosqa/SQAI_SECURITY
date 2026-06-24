package com.sqai.strategies.service;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class ChunkingServiceTest {
    @Test
    void testChunkTextReturnsEmptyListForEmptyInput() {
        ChunkingService service = new ChunkingServiceImpl();
        List<String> result = service.chunkText("", 100, 0);
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void testChunkingWithLongTextAndNoOverlap() {
        ChunkingService service = new ChunkingServiceImpl();
        String text = "Esta es la primera oración. Aquí va la segunda. Y finalmente la tercera oración.";
        List<String> result = service.chunkText(text, 40, 0);
        assertEquals(3, result.size());
        assertTrue(result.get(0).contains("primera oración"));
        assertTrue(result.get(1).contains("segunda."));
        assertTrue(result.get(2).contains("tercera oración"));
    }

    @Test
    void testChunkingWithOverlap() {
        ChunkingService service = new ChunkingServiceImpl();
        String text = "Uno. Dos. Tres. Cuatro. Cinco. Seis.";
        List<String> result = service.chunkText(text, 15, 5);
        assertTrue(result.size() > 1);
        // El solapamiento debe estar presente
        for (int i = 1; i < result.size(); i++) {
            String prev = result.get(i - 1);
            String curr = result.get(i);
            assertTrue(prev.substring(prev.length() - 5).equals(curr.substring(0, Math.min(5, curr.length()))) ||
                       curr.contains(prev.substring(prev.length() - 5)));
        }
    }

    @Test
    void testChunkingWithChunkSizeGreaterThanText() {
        ChunkingService service = new ChunkingServiceImpl();
        String text = "Texto corto.";
        List<String> result = service.chunkText(text, 100, 0);
        assertEquals(1, result.size());
        assertEquals("Texto corto.", result.get(0));
    }

    @Test
    void testChunkingWithNullText() {
        ChunkingService service = new ChunkingServiceImpl();
        List<String> result = service.chunkText(null, 50, 0);
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }
}
