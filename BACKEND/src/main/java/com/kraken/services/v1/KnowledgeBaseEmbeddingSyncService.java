package com.kraken.services.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.responses.v1.TestCaseVectorSyncResultDTO;
import com.kraken.models.KnowledgeBaseRecord;
import com.kraken.repositories.KnowledgeBaseRecordRepository;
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

/**
 * Servicio para la sincronización de registros de la base de conocimiento
 * con el endpoint de embeddings del workflow N8N.
 *
 * Consume: POST ${KNOWLEDGE_BASE_EMBEDDING_SYNC_ENDPOINT} (env var ACA; sin default hardcodeado)
 * Body esperado:
 * {
 *   "test_cases": [
 *     {
 *       "id", "flow", "sector", "service", "title", "description",
 *       "test_type", "output_type_format", "test_standard_transversal", "detail"
 *     }
 *   ]
 * }
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class KnowledgeBaseEmbeddingSyncService {

    private static final String WEBHOOK_RETRY_MESSAGE = "Tuvimos un problema de conexión al sincronizar. Por favor, inténtalo nuevamente.";
    private static final String WEBHOOK_UNAVAILABLE_MESSAGE = "El servicio de sincronización no está disponible en este momento. Por favor, inténtalo nuevamente.";

    private final KnowledgeBaseRecordRepository repository;
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${knowledge.base.embedding.sync.endpoint:}")
    private String embeddingSyncEndpoint;

    @Value("${ai.backend.api-key:}")
    private String apiKey;

    @Value("${ai.backend.api-key-header-name:X-API-KEY}")
    private String apiKeyHeaderName;

    private enum OperationType {
        CREATE("create"),
        UPDATE("update"),
        DELETE_KEEP("delete"),
        DELETE_SOFT("delete");

        final String action;

        OperationType(String action) {
            this.action = action;
        }
    }

    /**
     * Sincroniza una lista de IDs seleccionados desde el frontend.
     * Envía los registros al endpoint de embeddings y marca is_synced = true.
     */
    @Transactional
    public TestCaseVectorSyncResultDTO syncSelected(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new TestCaseVectorSyncResultDTO(
                    "sync", 0, 0, 0, List.of(),
                    "No se proporcionaron IDs para sincronizar", LocalDateTime.now());
        }

        List<KnowledgeBaseRecord> records = repository.findAllById(ids);
        if (records.isEmpty()) {
            return new TestCaseVectorSyncResultDTO(
                    "sync", ids.size(), 0, ids.size(), ids.stream().map(String::valueOf).toList(),
                    "No se encontraron registros para los IDs proporcionados", LocalDateTime.now());
        }

        return sendAndMark(records);
    }

    /**
     * Sincroniza todos los registros que aún no han sido sincronizados (is_synced = false).
     */
    @Transactional
    public TestCaseVectorSyncResultDTO syncPending() {
        List<KnowledgeBaseRecord> records = repository.findByIsApproveTrueAndIsSyncedFalseAndDeletedAtIsNull();
        if (records.isEmpty()) {
            return new TestCaseVectorSyncResultDTO(
                    "sync", 0, 0, 0, List.of(),
                    "No hay registros pendientes de sincronización", LocalDateTime.now());
        }
        return sendAndMark(records);
    }

    @Transactional
    public TestCaseVectorSyncResultDTO syncApproved() {
        List<KnowledgeBaseRecord> candidates = repository.findByIsApproveTrueAndIsSyncedFalseAndDeletedAtIsNull();
        return sendAndMark(HttpMethod.POST, candidates, OperationType.CREATE);
    }

    @Transactional
    public TestCaseVectorSyncResultDTO updateApproved() {
        List<KnowledgeBaseRecord> candidates = repository.findApprovedSyncedAndUpdatedAfterSynced();
        return sendAndMark(HttpMethod.POST, candidates, OperationType.UPDATE);
    }

    @Transactional
    public TestCaseVectorSyncResultDTO deleteDisapproved() {
        List<KnowledgeBaseRecord> disapproved = repository.findByIsApproveFalseAndIsSyncedTrueAndDeletedAtIsNull();
        List<KnowledgeBaseRecord> candidates = disapproved.stream()
                .filter(r -> r.getSyncedAt() != null)
                .toList();
        return sendAndMark(HttpMethod.DELETE, candidates, OperationType.DELETE_KEEP);
    }

    @Transactional
    public TestCaseVectorSyncResultDTO deleteDisapprovedById(Long id) {
        LocalDateTime now = LocalDateTime.now();

        if (id == null) {
            return new TestCaseVectorSyncResultDTO(
                    "soft-delete", 0, 0, 0, List.of(),
                    "No se proporcionó el ID para marcar eliminado", now);
        }

        Optional<KnowledgeBaseRecord> optional = repository.findById(id);
        if (optional.isEmpty()) {
            return new TestCaseVectorSyncResultDTO(
                    "soft-delete", 1, 0, 1, List.of(String.valueOf(id)),
                    "No se encontró el registro para el ID proporcionado", now);
        }

        KnowledgeBaseRecord record = optional.get();
        if (record.getDeletedAt() != null) {
            return new TestCaseVectorSyncResultDTO(
                    "soft-delete", 1, 1, 0, List.of(),
                    "El registro ya tenía fecha de eliminación", now);
        }

        if (!record.isSynced() || record.getSyncedAt() == null) {
            return new TestCaseVectorSyncResultDTO(
                    "soft-delete", 1, 0, 1, List.of(String.valueOf(id)),
                    "El registro no está sincronizado en embeddings", now);
        }

        record.setDeletedAt(now);
        repository.save(record);

        return new TestCaseVectorSyncResultDTO(
                "soft-delete", 1, 1, 0, List.of(),
                "Registro marcado para la eliminación, este será eliminado totalmente cuando se finalice la sincronización", now);
    }

    @Transactional
    public TestCaseVectorSyncResultDTO deleteDeleted() {
        List<KnowledgeBaseRecord> deleted = repository.findByDeletedAtIsNotNullAndIsSyncedTrue();
        List<KnowledgeBaseRecord> candidates = deleted.stream()
                .filter(r -> r.getSyncedAt() != null)
                .toList();
        return sendAndMark(HttpMethod.DELETE, candidates, OperationType.DELETE_SOFT);
    }

    @Transactional
    public TestCaseVectorSyncResultDTO approveAndSyncPending(List<Long> ids, String approvedBy) {
        if (ids == null || ids.isEmpty()) {
            return new TestCaseVectorSyncResultDTO(
                    "approve-sync", 0, 0, 0, List.of(),
                    "No se proporcionaron IDs para aprobar", LocalDateTime.now());
        }

        List<KnowledgeBaseRecord> records = repository.findAllById(ids).stream()
                .filter(r -> r.getDeletedAt() == null)
                .toList();

        if (records.isEmpty()) {
            return new TestCaseVectorSyncResultDTO(
                    "approve-sync", ids.size(), 0, ids.size(), ids.stream().map(String::valueOf).toList(),
                    "No se encontraron registros activos para aprobar", LocalDateTime.now());
        }

        records.forEach(r -> {
            r.setApprove(true);
            r.setApprovedBy((approvedBy == null || approvedBy.isBlank()) ? null : approvedBy.trim());
            r.setSynced(false);
            r.setSyncedAt(null);
        });
        repository.saveAll(records);

        return sendAndMark(records);
    }

    @Transactional(readOnly = true)
    public TestCaseVectorSyncResultDTO removeDisapprovedFromEmbeddings(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new TestCaseVectorSyncResultDTO(
                    "delete", 0, 0, 0, List.of(),
                    "No se proporcionaron IDs para eliminar de embeddings", LocalDateTime.now());
        }

        List<Long> disapprovedIds = repository.findAllById(ids).stream()
            .filter(r -> !r.isApprove() || r.getDeletedAt() != null)
                .map(KnowledgeBaseRecord::getId)
                .toList();

        if (disapprovedIds.isEmpty()) {
            return new TestCaseVectorSyncResultDTO(
                    "delete", ids.size(), 0, ids.size(), ids.stream().map(String::valueOf).toList(),
                    "No hay casos desaprobados para eliminar de embeddings", LocalDateTime.now());
        }

        return sendDeleteEvent(disapprovedIds, "disapproved");
    }

    @Transactional
    public TestCaseVectorSyncResultDTO softDeleteAndNotify(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return new TestCaseVectorSyncResultDTO(
                    "soft-delete", 0, 0, 0, List.of(),
                    "No se proporcionaron IDs para soft delete", LocalDateTime.now());
        }

        List<KnowledgeBaseRecord> records = repository.findAllById(ids).stream()
                .filter(r -> r.getDeletedAt() == null)
                .toList();

        if (records.isEmpty()) {
            return new TestCaseVectorSyncResultDTO(
                    "soft-delete", ids.size(), 0, ids.size(), ids.stream().map(String::valueOf).toList(),
                    "No se encontraron registros activos para soft delete", LocalDateTime.now());
        }

        LocalDateTime now = LocalDateTime.now();
        records.forEach(r -> {
            r.setDeletedAt(now);
            r.setSynced(false);
            r.setSyncedAt(null);
        });
        repository.saveAll(records);

        return sendDeleteEvent(records.stream().map(KnowledgeBaseRecord::getId).toList(), "soft-delete");
    }

    /**
     * Retorna contadores de registros sincronizados y pendientes.
     */
    public Map<String, Long> counters() {
        long synced = repository.countByIsSyncedTrueAndDeletedAtIsNull();
        long pending = repository.countByIsApproveTrueAndIsSyncedFalseAndDeletedAtIsNull();
        Map<String, Long> map = new LinkedHashMap<>();
        map.put("synced", synced);
        map.put("pending", pending);
        map.put("total", synced + pending);
        map.put("approvedToSync", pending);
        map.put("approvedToUpdate", repository.countApprovedAndUpdatedAfterSynced());
        map.put("disapprovedToDelete", repository.countByIsApproveFalseAndIsSyncedTrueAndSyncedAtIsNotNullAndDeletedAtIsNull());
        map.put("deletedToDelete", repository.countByDeletedAtIsNotNullAndIsSyncedTrueAndSyncedAtIsNotNull());
        return map;
    }

    private TestCaseVectorSyncResultDTO sendDeleteEvent(List<Long> ids, String reason) {
        int total = ids.size();

        if (embeddingSyncEndpoint == null || embeddingSyncEndpoint.isBlank()) {
            return new TestCaseVectorSyncResultDTO(
                    "delete", total, 0, total, ids.stream().map(String::valueOf).toList(),
                    WEBHOOK_UNAVAILABLE_MESSAGE, LocalDateTime.now());
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (apiKey != null && !apiKey.isBlank()) {
            headers.set(apiKeyHeaderName == null || apiKeyHeaderName.isBlank() ? "X-API-KEY" : apiKeyHeaderName, apiKey);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("action", "delete");
        payload.put("reason", reason);
        payload.put("test_case_ids", ids);

        HttpEntity<Object> entity = new HttpEntity<>(payload, headers);

        try {
            ResponseEntity<JsonNode> response = callWithRetry(HttpMethod.POST, entity);
            if (response.getStatusCode().is2xxSuccessful()) {
                return new TestCaseVectorSyncResultDTO(
                        "delete", total, total, 0, List.of(), "OK", LocalDateTime.now());
            }
            return new TestCaseVectorSyncResultDTO(
                    "delete", total, 0, total, ids.stream().map(String::valueOf).toList(),
                    WEBHOOK_RETRY_MESSAGE, LocalDateTime.now());
        } catch (Exception e) {
            return new TestCaseVectorSyncResultDTO(
                    "delete", total, 0, total, ids.stream().map(String::valueOf).toList(),
                    WEBHOOK_RETRY_MESSAGE, LocalDateTime.now());
        }
    }

    private TestCaseVectorSyncResultDTO sendAndMark(List<KnowledgeBaseRecord> records) {
        int total = records.size();

        if (embeddingSyncEndpoint == null || embeddingSyncEndpoint.isBlank()) {
            log.warn("KNOWLEDGE BASE EMBEDDING SYNC endpoint no configurado (knowledge.base.embedding.sync.endpoint)");
            return new TestCaseVectorSyncResultDTO(
                    "sync", total, 0, total,
                    records.stream().map(r -> String.valueOf(r.getId())).toList(),
                    WEBHOOK_UNAVAILABLE_MESSAGE, LocalDateTime.now());
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (apiKey != null && !apiKey.isBlank()) {
            headers.set(apiKeyHeaderName == null || apiKeyHeaderName.isBlank() ? "X-API-KEY" : apiKeyHeaderName, apiKey);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("test_cases", records.stream().map(this::toWebhookPayload).toList());

        HttpEntity<Object> entity = new HttpEntity<>(payload, headers);

        try {
            ResponseEntity<JsonNode> response = callWithRetry(HttpMethod.POST, entity);
            if (response.getStatusCode().is2xxSuccessful()) {
                LocalDateTime now = LocalDateTime.now();
                records.forEach(r -> { r.setSynced(true); r.setSyncedAt(now); });
                repository.saveAll(records);
                log.info("Knowledge base embedding sync: {} registros sincronizados exitosamente", total);
                return new TestCaseVectorSyncResultDTO(
                        "sync", total, total, 0, List.of(), "OK", now);
            } else {
                log.warn("Knowledge base embedding sync: respuesta no exitosa del endpoint: {}", response.getStatusCode());
                return new TestCaseVectorSyncResultDTO(
                        "sync", total, 0, total,
                        records.stream().map(r -> String.valueOf(r.getId())).toList(),
                        WEBHOOK_RETRY_MESSAGE, LocalDateTime.now());
            }
        } catch (HttpStatusCodeException e) {
            log.error("Knowledge base embedding sync HTTP error: status={} body={}", e.getStatusCode(), e.getResponseBodyAsString());
            return new TestCaseVectorSyncResultDTO(
                    "sync", total, 0, total,
                    records.stream().map(r -> String.valueOf(r.getId())).toList(),
                    WEBHOOK_RETRY_MESSAGE, LocalDateTime.now());
        } catch (ResourceAccessException e) {
            log.error("Knowledge base embedding sync connection error: {}", e.getMessage());
            return new TestCaseVectorSyncResultDTO(
                    "sync", total, 0, total,
                    records.stream().map(r -> String.valueOf(r.getId())).toList(),
                    WEBHOOK_RETRY_MESSAGE, LocalDateTime.now());
        } catch (Exception e) {
            log.error("Knowledge base embedding sync unexpected error", e);
            return new TestCaseVectorSyncResultDTO(
                    "sync", total, 0, total,
                    records.stream().map(r -> String.valueOf(r.getId())).toList(),
                    WEBHOOK_RETRY_MESSAGE, LocalDateTime.now());
        }
    }

    private TestCaseVectorSyncResultDTO sendAndMark(HttpMethod method, List<KnowledgeBaseRecord> records, OperationType op) {
        int total = records.size();
        if (total == 0) {
            return new TestCaseVectorSyncResultDTO(op.action, 0, 0, 0, List.of(), "No hay elementos para sincronizar", LocalDateTime.now());
        }

        if (embeddingSyncEndpoint == null || embeddingSyncEndpoint.isBlank()) {
            return new TestCaseVectorSyncResultDTO(
                    op.action,
                    total,
                    0,
                    total,
                    records.stream().map(r -> String.valueOf(r.getId())).toList(),
                    WEBHOOK_UNAVAILABLE_MESSAGE,
                    LocalDateTime.now());
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (apiKey != null && !apiKey.isBlank()) {
            headers.set(apiKeyHeaderName == null || apiKeyHeaderName.isBlank() ? "X-API-KEY" : apiKeyHeaderName, apiKey);
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("test_cases", records.stream().map(this::toWebhookPayload).toList());

        HttpEntity<Object> entity = new HttpEntity<>(payload, headers);

        try {
            ResponseEntity<JsonNode> response = callWithRetry(method, entity);
            if (!response.getStatusCode().is2xxSuccessful()) {
                return new TestCaseVectorSyncResultDTO(
                        op.action,
                        total,
                        0,
                        total,
                        records.stream().map(r -> String.valueOf(r.getId())).toList(),
                    WEBHOOK_RETRY_MESSAGE,
                        LocalDateTime.now());
            }

            if (op == OperationType.DELETE_SOFT) {
                // Eliminación completa: el webhook devuelve en data.id los IDs cuyos embeddings
                // fueron eliminados; esos registros se borran totalmente de la base de datos.
                List<Long> confirmedIds = extractDeletedIds(response.getBody());
                List<KnowledgeBaseRecord> toDelete = confirmedIds.isEmpty()
                        ? records
                        : records.stream().filter(r -> confirmedIds.contains(r.getId())).toList();

                repository.deleteAll(toDelete);

                int deleted = toDelete.size();
                List<String> notDeleted = records.stream()
                        .filter(r -> !toDelete.contains(r))
                        .map(r -> String.valueOf(r.getId()))
                        .toList();
                return new TestCaseVectorSyncResultDTO(
                        op.action, total, deleted, total - deleted, notDeleted,
                        "Registros eliminados completamente de embeddings y de la base de datos", LocalDateTime.now());
            }

            applySyncResult(records, op);
            repository.saveAll(records);

            return new TestCaseVectorSyncResultDTO(op.action, total, total, 0, List.of(), "OK", LocalDateTime.now());
        } catch (HttpStatusCodeException e) {
            log.error("Knowledge base embedding sync HTTP error: status={} body={}", e.getStatusCode(), e.getResponseBodyAsString());
            return new TestCaseVectorSyncResultDTO(
                    op.action,
                    total,
                    0,
                    total,
                    records.stream().map(r -> String.valueOf(r.getId())).toList(),
                    WEBHOOK_RETRY_MESSAGE,
                    LocalDateTime.now());
        } catch (ResourceAccessException e) {
            log.error("Knowledge base embedding sync connection error: {}", e.getMessage());
            return new TestCaseVectorSyncResultDTO(
                    op.action,
                    total,
                    0,
                    total,
                    records.stream().map(r -> String.valueOf(r.getId())).toList(),
                    WEBHOOK_RETRY_MESSAGE,
                    LocalDateTime.now());
        } catch (Exception e) {
            log.error("Knowledge base embedding sync unexpected error", e);
            return new TestCaseVectorSyncResultDTO(
                    op.action,
                    total,
                    0,
                    total,
                    records.stream().map(r -> String.valueOf(r.getId())).toList(),
                    WEBHOOK_RETRY_MESSAGE,
                    LocalDateTime.now());
        }
    }

    /**
     * Extrae los IDs confirmados como eliminados desde la respuesta del webhook.
     * Soporta los formatos:
     *   { "data": { "id": ["4203"] } }
     *   { "data": { "id": "4203" } }
     *   { "data": { "ids": [4203] } }
     *   [ { "data": { "id": ["4203"] } } ]   (respuesta envuelta en array, típica de n8n)
     */
    private List<Long> extractDeletedIds(JsonNode body) {
        if (body == null) {
            return List.of();
        }

        JsonNode root = body.isArray() && !body.isEmpty() ? body.get(0) : body;
        JsonNode data = root.path("data");
        JsonNode idNode = data.path("id");
        if (idNode.isMissingNode() || idNode.isNull()) {
            idNode = data.path("ids");
        }
        if (idNode.isMissingNode() || idNode.isNull()) {
            return List.of();
        }

        List<Long> ids = new ArrayList<>();
        if (idNode.isArray()) {
            idNode.forEach(n -> addParsedId(ids, n));
        } else {
            addParsedId(ids, idNode);
        }
        return ids;
    }

    private void addParsedId(List<Long> ids, JsonNode node) {
        if (node == null || node.isNull()) {
            return;
        }
        try {
            ids.add(Long.parseLong(node.asText().trim()));
        } catch (NumberFormatException e) {
            log.warn("ID de eliminación no parseable en respuesta de embeddings: {}", node.asText());
        }
    }

    private void applySyncResult(List<KnowledgeBaseRecord> records, OperationType op) {
        LocalDateTime now = LocalDateTime.now();
        switch (op) {
            case CREATE, UPDATE -> records.forEach(r -> {
                r.setSynced(true);
                r.setSyncedAt(now);
            });
            case DELETE_KEEP, DELETE_SOFT -> records.forEach(r -> {
                r.setSynced(false);
                r.setSyncedAt(null);
            });
        }
    }

    /**
     * Construye el payload de cada test_case esperado por el webhook N8N.
     * Formato:
     * {
     *   "id": 1,
     *   "flow": "...",
     *   "sector": "...",
     *   "service": "...",
     *   "title": "...",
     *   "description": "...",
     *   "test_type": "funcionales",
     *   "output_type_format": "structured|gherkin",
     *   "test_standard_transversal": null,
     *   "detail": "..."
     * }
     */
    private Map<String, Object> toWebhookPayload(KnowledgeBaseRecord r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", r.getId());
        map.put("flow", r.getFlow() != null ? r.getFlow() : "");
        map.put("sector", r.getSector() != null ? r.getSector() : "");
        map.put("service", r.getService() != null ? r.getService() : "");
        map.put("title", r.getTitle() != null ? r.getTitle() : "");
        map.put("description", r.getDescription() != null ? r.getDescription() : "");
        map.put("test_type", r.getTestType() != null ? r.getTestType() : "");
        map.put("output_type_format", r.getOutputTypeFormat() != null ? r.getOutputTypeFormat() : "structured");
        map.put("test_standard_transversal", normalizeTestStandardTransversal(r.getTestStandardTransversal()));
        map.put("detail", r.getDetail() != null ? r.getDetail() : "");
        return map;
    }

    private String normalizeTestStandardTransversal(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = value.trim();
        if ("n/a".equalsIgnoreCase(normalized) || "na".equalsIgnoreCase(normalized) || "null".equalsIgnoreCase(normalized)) {
            return null;
        }
        return normalized;
    }

    private ResponseEntity<JsonNode> callWithRetry(HttpMethod method, HttpEntity<Object> entity) {
        int maxRetries = 3;
        int attempt = 0;
        while (attempt < maxRetries) {
            try {
                return restTemplate.exchange(embeddingSyncEndpoint, method, entity, JsonNode.class);
            } catch (ResourceAccessException e) {
                attempt++;
                log.warn("Intento {} de {}: Error de conexión al endpoint de embeddings, reintentando... ({})", attempt, maxRetries, e.getMessage());
                try { Thread.sleep(2000); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; }
            }
        }
        throw new ResourceAccessException("No se pudo conectar al endpoint de embeddings después de " + maxRetries + " intentos");
    }
}
