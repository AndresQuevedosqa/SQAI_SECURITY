package com.kraken.services.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.responses.v1.TestCaseVectorSyncResultDTO;
import com.kraken.models.KnowledgeBaseRecord;
import com.kraken.repositories.KnowledgeBaseRecordRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestTemplate;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class KnowledgeBaseEmbeddingSyncServiceTest {

    @Mock
    private KnowledgeBaseRecordRepository repository;

    @Mock
    private RestTemplate restTemplate;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @InjectMocks
    private KnowledgeBaseEmbeddingSyncService service;

    @Test
    @SuppressWarnings("unchecked")
    void syncSelected_sendsExpectedWebhookPayloadContract() {
        ReflectionTestUtils.setField(service, "embeddingSyncEndpoint", "http://localhost:9999/mock-sync");
        ReflectionTestUtils.setField(service, "apiKey", "");

        KnowledgeBaseRecord record = KnowledgeBaseRecord.builder()
                .id(1L)
                .flow("Inicio de sesion")
                .sector("Autenticacion")
                .service("Login")
                .title("Validar inicio de sesion con credenciales validas")
                .description("El usuario ingresa usuario y contrasena correctos y el sistema permite el acceso")
                .testType("funcionales")
                .outputTypeFormat("structured")
                .testStandardTransversal("N/A")
                .detail("Precondiciones:\n- 1. Portal disponible")
                .build();

        when(repository.findAllById(List.of(1L))).thenReturn(List.of(record));
        JsonNode okResponse = new ObjectMapper().createObjectNode();
        when(restTemplate.exchange(eq("http://localhost:9999/mock-sync"), eq(HttpMethod.POST), any(HttpEntity.class), eq(JsonNode.class)))
            .thenReturn(ResponseEntity.ok(okResponse));
        when(repository.saveAll(any(List.class))).thenReturn(List.of(record));

        TestCaseVectorSyncResultDTO result = service.syncSelected(List.of(1L));

        assertEquals(1, result.total());
        assertEquals(1, result.success());
        assertEquals(0, result.failed());

        ArgumentCaptor<HttpEntity<Object>> captor = ArgumentCaptor.forClass((Class) HttpEntity.class);
        verify(restTemplate).exchange(eq("http://localhost:9999/mock-sync"), eq(HttpMethod.POST), captor.capture(), eq(JsonNode.class));

        Map<String, Object> body = (Map<String, Object>) captor.getValue().getBody();
        List<Map<String, Object>> testCases = (List<Map<String, Object>>) body.get("test_cases");

        assertEquals(1, testCases.size());

        Map<String, Object> payload = new LinkedHashMap<>(testCases.get(0));
        assertEquals(1L, payload.get("id"));
        assertEquals("Inicio de sesion", payload.get("flow"));
        assertEquals("Autenticacion", payload.get("sector"));
        assertEquals("Login", payload.get("service"));
        assertEquals("Validar inicio de sesion con credenciales validas", payload.get("title"));
        assertEquals("El usuario ingresa usuario y contrasena correctos y el sistema permite el acceso", payload.get("description"));
        assertEquals("funcionales", payload.get("test_type"));
        assertEquals("structured", payload.get("output_type_format"));
        assertNull(payload.get("test_standard_transversal"));
        assertEquals("Precondiciones:\n- 1. Portal disponible", payload.get("detail"));

        assertFalse(payload.containsKey("structured"));
        assertTrue(payload.containsKey("test_type"));
        assertTrue(payload.containsKey("output_type_format"));
        assertTrue(payload.containsKey("test_standard_transversal"));
    }
}
