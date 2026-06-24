package com.kraken.services.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.responses.v1.TestCaseVectorSyncResultDTO;
import com.kraken.dto.responses.v1.TestCaseVectorSyncCountersDTO;
import com.kraken.models.TestCase;
import com.kraken.repositories.TestCaseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;
/**
 * Servicio auxiliar para la sincronización de casos de prueba con un endpoint externo.
 * Esta parte del servicio implementa la lógica de envío de casos de prueba a un endpoint remoto, manejo de respuestas, actualización de estados de sincronización y transformación de entidades
 * en estructuras compatibles con el formato esperado por el servicio externo.

 * Este bloque asegura que los casos de prueba puedan ser sincronizados con sistemas externos de manera robusta, manejando distintos tipos de operaciones, errores de comunicación y actualizando el estado de sincronización
 * en el repositorio local.
 */

@Service
@RequiredArgsConstructor
@Slf4j
public class TestCaseVectorSyncService {

    private final TestCaseRepository repository;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${testcase.vector.sync.endpoint:}")
    private String syncEndpoint;

    @Value("${ai.backend.api-key}")
    private String apiKey;

    @Value("${ai.backend.api-key-header-name:X-API-KEY}")
    private String apiKeyHeaderName;

    @Transactional
    public TestCaseVectorSyncResultDTO syncApproved() {
        // PHP: where is_approved = true (no filtro por is_synced en la llamada)
        List<TestCase> candidates = repository.findByIsApprovedTrueAndIsSyncedFalseAndDeletedAtIsNull();
        return sendAndMark(HttpMethod.POST, candidates, OperationType.CREATE);
    }

    @Transactional
    public TestCaseVectorSyncResultDTO updateApproved() {
        // PHP: is_approved = true, is_synced = true, synced_at not null, updated_at > synced_at
        List<TestCase> approved = repository.findByIsApprovedTrueAndDeletedAtIsNull();
        List<TestCase> candidates = approved.stream()
                .filter(tc -> tc.isSynced())
                .filter(tc -> tc.getSyncedAt() != null)
                .filter(tc -> tc.getUpdatedAt() != null && tc.getUpdatedAt().isAfter(tc.getSyncedAt()))
                .collect(Collectors.toList());
        return sendAndMark(HttpMethod.POST, candidates, OperationType.UPDATE);
    }

    @Transactional
    public TestCaseVectorSyncResultDTO deleteDisapproved() {
        // PHP: is_approved = false, is_synced = true, synced_at not null
        List<TestCase> disapproved = repository.findByIsApprovedFalseAndIsSyncedTrueAndDeletedAtIsNull();
        List<TestCase> candidates = disapproved.stream()
                .filter(tc -> tc.getSyncedAt() != null)
                .collect(Collectors.toList());
        return sendAndMark(HttpMethod.DELETE, candidates, OperationType.DELETE_KEEP);
    }

    @Transactional
    public TestCaseVectorSyncResultDTO deleteDeleted() {
        // PHP: onlyTrashed (deleted_at not null), is_synced = true, synced_at not null
        List<TestCase> deleted = repository.findByDeletedAtIsNotNullAndIsSyncedTrue();
        List<TestCase> candidates = deleted.stream()
                .filter(tc -> tc.getSyncedAt() != null)
                .collect(Collectors.toList());
        return sendAndMark(HttpMethod.DELETE, candidates, OperationType.DELETE_FORCE);
    }

    public TestCaseVectorSyncCountersDTO counters() {
        long approvedToSync = repository.countByIsApprovedTrueAndIsSyncedFalseAndDeletedAtIsNull();
        long approvedToUpdate = repository.countApprovedAndUpdatedAfterSynced();
        long disapprovedToDelete = repository.countByIsApprovedFalseAndIsSyncedTrueAndSyncedAtIsNotNullAndDeletedAtIsNull();
        long deletedToDelete = repository.countByDeletedAtIsNotNullAndIsSyncedTrueAndSyncedAtIsNotNull();
        return new TestCaseVectorSyncCountersDTO(
                approvedToSync,
                approvedToUpdate,
                disapprovedToDelete,
                deletedToDelete
        );
    }
    private ResponseEntity<JsonNode> callWebhookWithRetry(String url, HttpMethod method, HttpEntity<Object> entity){
        int maxRetries = 3;
        int attempt = 0;
        while (attempt < maxRetries) {
            try {
                return restTemplate.exchange(url, method, entity, JsonNode.class);
            } catch (ResourceAccessException e) {
                attempt++;
                log.warn("Intento {} de {}: Error de conexión al endpoint, reintentando... ({})", attempt, maxRetries, e.getMessage());
                try { Thread.sleep(2000); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
            }
        }
        throw new ResourceAccessException("No se pudo conectar al endpoint después de " + maxRetries + " intentos");
    }

    private TestCaseVectorSyncResultDTO sendAndMark(HttpMethod method, List<TestCase> items, OperationType op) {
        String action = op.action;
        int total = items.size();
        if (total == 0) {
            return new TestCaseVectorSyncResultDTO(action, 0, 0, 0, List.of(), "No hay elementos para sincronizar", LocalDateTime.now());
        }

        if (syncEndpoint == null || syncEndpoint.isBlank()) {
            log.warn("TEST CASE VECTOR SYNC endpoint no configurado (testcase.vector.sync.endpoint)");
            return new TestCaseVectorSyncResultDTO(action, total, 0, total,
                    items.stream().map(this::idOf).toList(),
                    "Endpoint no configurado", items.isEmpty() ? LocalDateTime.now() : items.get(0).getExecutedAt());
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (apiKey != null && !apiKey.isBlank()) {
            headers.set(apiKeyHeaderName == null || apiKeyHeaderName.isBlank() ? "X-API-KEY" : apiKeyHeaderName, apiKey);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("test_cases", items.stream().map(this::toArrayLike).toList());

        HttpEntity<Object> entity = new HttpEntity<>(payload, headers);

        try {
            ResponseEntity<JsonNode> response = callWebhookWithRetry(syncEndpoint, method, entity);
            if (response.getStatusCode().is2xxSuccessful()) {
                int success = 0;
                try {
                    JsonNode body = response.getBody();
                    if (body != null && body.isArray()) {
                        for (JsonNode node : body) {
                            String id = extractIdFromResponse(node, op);
                            if (id != null) {
                                Optional<TestCase> opt = repository.findById(id);
                                if (opt.isPresent()) {
                                    TestCase tc = opt.get();
                                    applySyncResult(tc, op);
                                    repository.save(tc);
                                    success++;
                                }
                            }
                        }
                    }
                } catch (Exception parseEx) {
                    // Si no es un arreglo, asumimos éxito global
                    success = total;
                    markAll(items, op);
                    repository.saveAll(items);
                }
                return new TestCaseVectorSyncResultDTO(action, total, success, total - success, List.of(), "OK", items.isEmpty() ? null : items.get(0).getExecutedAt());
            } else {
                return new TestCaseVectorSyncResultDTO(action, total, 0, total,
                        items.stream().map(this::idOf).toList(),
                        "Respuesta no exitosa del endpoint: " + response.getStatusCode(), items.isEmpty() ? LocalDateTime.now() : items.get(0).getExecutedAt()) ;
            }
        } catch (HttpStatusCodeException e) {
            log.error("Sync HTTP error: status={} body={}", e.getStatusCode(), e.getResponseBodyAsString());
            return new TestCaseVectorSyncResultDTO(action, total, 0, total,
                    items.stream().map(this::idOf).toList(),
                    "Error HTTP: " + e.getStatusCode(), items.isEmpty() ? LocalDateTime.now() : items.get(0).getExecutedAt());
        } catch (ResourceAccessException e) {
            log.error("Sync connection error", e);
            return new TestCaseVectorSyncResultDTO(action, total, 0, total,
                    items.stream().map(this::idOf).toList(),
                    "Error de conexión al endpoint", items.isEmpty() ? LocalDateTime.now() : items.get(0).getExecutedAt());
        } catch (Exception e) {
            log.error("Unexpected sync error", e);
            return new TestCaseVectorSyncResultDTO(action, total, 0, total,
                    items.stream().map(this::idOf).toList(),
                    "Error inesperado: " + e.getMessage(), items.isEmpty() ? LocalDateTime.now() : items.get(0).getExecutedAt());
        }
    }

    private enum OperationType { CREATE("create"), UPDATE("update"), DELETE_KEEP("delete"), DELETE_FORCE("delete");
        final String action; OperationType(String a){this.action=a;}
    }

    private void markAll(List<TestCase> items, OperationType op) {
        LocalDateTime now = LocalDateTime.now();
        switch (op) {
            case CREATE, UPDATE -> items.forEach(tc -> { tc.setSynced(true); tc.setSyncedAt(now); });
            case DELETE_KEEP -> items.forEach(tc -> { tc.setSynced(false); tc.setSyncedAt(null); });
            case DELETE_FORCE -> items.forEach(tc -> {}); // se maneja por item si llega respuesta
        }
    }

    private void applySyncResult(TestCase tc, OperationType op) {
        LocalDateTime now = LocalDateTime.now();
        switch (op) {
            case CREATE, UPDATE -> { tc.setSynced(true); tc.setSyncedAt(now); }
            case DELETE_KEEP -> { tc.setSynced(false); tc.setSyncedAt(null); }
            case DELETE_FORCE -> { repository.delete(tc); }
        }
    }

    private String extractIdFromResponse(JsonNode node, OperationType op) {
        // PHP: en create/update usa idNumber; en delete usa id
        JsonNode idNode = (op == OperationType.CREATE || op == OperationType.UPDATE) ? node.get("idNumber") : node.get("id");
        if (idNode == null || idNode.isNull()) {
            // Fallback: intentar ambos
            idNode = node.get("idNumber");
            if (idNode == null || idNode.isNull()) idNode = node.get("id");
        }
        if (idNode != null && !idNode.isNull()) {
            return idNode.asText();
        }
        return null;
    }

    private String idOf(TestCase tc) {
        return tc.getRandomId() != null && !tc.getRandomId().isBlank() ? tc.getRandomId() : tc.getTestAutomationId();
    }

    private Map<String, Object> toArrayLike(TestCase tc) {
        Map<String, Object> map = new LinkedHashMap<>();
        // Campos similares a Eloquent -> toArray()
        map.put("id", tc.getRandomId() != null ? tc.getRandomId() : tc.getTestAutomationId());
        map.put("idNumber", tc.getRandomId() != null ? tc.getRandomId() : tc.getTestAutomationId()); // redundante para compatibilidad
        map.put("randomId", tc.getRandomId());
        map.put("is_approved", tc.isApproved());
        map.put("is_synced", tc.isSynced());
        map.put("created_at", safeIso(tc.getCreatedAt()));
        map.put("updated_at", safeIso(tc.getUpdatedAt()));
        map.put("synced_at", safeIso(tc.getSyncedAt()));
        map.put("deleted_at", safeIso(tc.getDeletedAt()));
        if (tc.getAttributes() != null) {
            try {
                map.put("attributes", objectMapper.readTree(tc.getAttributes()));
            } catch (Exception ex) {
                map.put("attributes", tc.getAttributes());
            }
        }
        Map<String, Object> testType = new LinkedHashMap<>();
        if (tc.getTestType() != null) {
            testType.put("id", tc.getTestType().getId());
            testType.put("slug", tc.getTestType().getSlug());
            testType.put("name", tc.getTestType().getName());
            testType.put("description", tc.getTestType().getDescription());
        }
        map.put("testType", testType.isEmpty() ? null : testType);
        map.put("test_type", testType.isEmpty() ? null : testType); // alias snake_case
        return map;
    }

    private String safeIso(LocalDateTime dt) {
        return dt == null ? null : dt.toString();
    }
}
