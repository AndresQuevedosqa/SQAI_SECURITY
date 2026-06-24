package com.sqai.strategies.service;

import com.sqai.strategies.dto.N8NPayload;
import com.sqai.strategies.exception.N8NInvalidResponseException;
import com.sqai.strategies.exception.N8NServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.web.client.ResourceAccessException;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class N8NOrchestrationServiceTest {

    @Mock
    private N8nClient n8nClient;

    private N8NOrchestrationService service;

    private static final String VALID_RESPONSE =
        "{\"globalScore\": 4, \"risks\": [{\"id\": \"R1\", \"description\": \"Riesgo de autenticación\"}]}";

    private static final Duration TIMEOUT = Duration.ofSeconds(30);

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new N8NOrchestrationService(n8nClient, new ResponseValidator());
    }

    private static N8NPayload mkPayload(Long id, Long org, Long client, Long product, Long module,
                                        String ctx, List<String> docs) {
        List<N8NPayload.DocumentItem> items = docs.stream()
            .map(d -> new N8NPayload.DocumentItem("doc.txt", "txt", "NATURAL_LANGUAGE", d))
            .toList();
        return new N8NPayload(id, org, client, product, module, ctx, items);
    }

    @Test
    void callWithTimeout_happyPath_returnsValidResponse() {
        N8NPayload payload = mkPayload(1L, 10L, 20L, 30L, 40L, "Contexto de prueba", List.of("doc1"));
        when(n8nClient.callRiskAnalysisWebhook(eq(payload), anyInt())).thenReturn(VALID_RESPONSE);

        String result = service.callWithTimeout(payload, TIMEOUT);

        assertEquals(VALID_RESPONSE, result);
        verify(n8nClient).callRiskAnalysisWebhook(eq(payload), eq(30));
    }

    @Test
    void callWithTimeout_timeout_throwsN8NServiceException() {
        N8NPayload payload = mkPayload(2L, 10L, 20L, 30L, 40L, "Contexto", List.of("doc1"));
        when(n8nClient.callRiskAnalysisWebhook(any(), anyInt()))
            .thenThrow(new ResourceAccessException("Read timed out"));

        N8NServiceException ex = assertThrows(N8NServiceException.class,
            () -> service.callWithTimeout(payload, TIMEOUT));

        assertTrue(ex.getMessage().contains("timeout") || ex.getMessage().contains("N8N no disponible"));
    }

    @Test
    void callWithTimeout_invalidResponse_throwsN8NInvalidResponseException() {
        N8NPayload payload = mkPayload(3L, 10L, 20L, 30L, 40L, "Contexto", List.of("doc1"));
        when(n8nClient.callRiskAnalysisWebhook(any(), anyInt()))
            .thenReturn("{\"status\": \"ok\"}"); // falta globalScore y risks

        assertThrows(N8NInvalidResponseException.class,
            () -> service.callWithTimeout(payload, TIMEOUT));
    }

    @Test
    void callWithTimeout_nullResponse_throwsN8NInvalidResponseException() {
        N8NPayload payload = mkPayload(4L, 10L, 20L, 30L, 40L, "Contexto", List.of());
        when(n8nClient.callRiskAnalysisWebhook(any(), anyInt())).thenReturn(null);

        assertThrows(N8NInvalidResponseException.class,
            () -> service.callWithTimeout(payload, TIMEOUT));
    }

    @Test
    void callWithTimeout_globalScoreOutOfRange_throwsN8NInvalidResponseException() {
        N8NPayload payload = mkPayload(5L, 10L, 20L, 30L, 40L, "Contexto", List.of());
        when(n8nClient.callRiskAnalysisWebhook(any(), anyInt()))
            .thenReturn("{\"globalScore\": 150, \"risks\": []}"); // fuera de rango 0-100

        assertThrows(N8NInvalidResponseException.class,
            () -> service.callWithTimeout(payload, TIMEOUT));
    }
}
