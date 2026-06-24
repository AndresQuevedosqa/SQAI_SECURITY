package com.sqai.strategies.service;

import com.kraken.KrakenHydraApplication;
import com.sqai.strategies.dto.CreateKnowledgeRuleRequest;
import com.sqai.strategies.dto.KnowledgeRuleDTO;
import com.sqai.strategies.dto.KnowledgeRuleListResponse;
import com.sqai.strategies.entity.KnowledgeRule;
import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.model.KnowledgeChunk;
import com.sqai.strategies.repository.KnowledgeRuleRepository;
import com.sqai.strategies.repository.RiskAuditLogRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
public class KnowledgeRuleServiceIntegrationTest {

    @Autowired KnowledgeRuleService service;
    @Autowired KnowledgeRuleRepository ruleRepo;
    @Autowired RiskAuditLogRepository auditLogRepo;
    @Autowired SupabaseClientImpl supabaseClient;

    private static final Long TEST_ORG = 2L;
    private static final String TEST_ORG_UUID =
        String.format("00000000-0000-0000-0000-%012d", TEST_ORG);
    private static final Long TEST_CREATED_BY = 1L;

    private final List<Long> createdRuleIds = new ArrayList<>();
    private final List<String> createdChunkIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        createdRuleIds.clear();
        createdChunkIds.clear();
    }

    @AfterEach
    void cleanup() {
        for (Long id : createdRuleIds) {
            auditLogRepo.findAll().stream()
                .filter(l -> id.equals(l.getEntityId()))
                .forEach(l -> auditLogRepo.deleteById(l.getId()));
            ruleRepo.deleteById(id);
        }
        if (!createdChunkIds.isEmpty()) {
            try {
                supabaseClient.markChunksObsolete(createdChunkIds, TEST_ORG_UUID);
            } catch (Exception ignored) {}
        }
    }

    private CreateKnowledgeRuleRequest buildRequest(String content) {
        CreateKnowledgeRuleRequest req = new CreateKnowledgeRuleRequest();
        req.setOrgId(TEST_ORG);
        req.setCreatedBy(TEST_CREATED_BY);
        req.setContent(content);
        return req;
    }

    // ── B-24: createRule ─────────────────────────────────────────────────────

    @Test
    void createRule_b24_persisteEnMySQLYCreaChunkEnSupabase() {
        CreateKnowledgeRuleRequest req = buildRequest(
            "El sistema debe validar autenticacion multifactor para B-24 integration test.");

        KnowledgeRuleDTO dto = service.createRule(req);

        assertNotNull(dto.getId(), "Debe retornar DTO con id asignado");
        createdRuleIds.add(dto.getId());

        assertEquals("ACTIVE", dto.getStatus());

        KnowledgeRule fromDb = ruleRepo.findById(dto.getId()).orElseThrow(
            () -> new AssertionError("KnowledgeRule debe existir en MySQL"));
        assertEquals("ACTIVE", fromDb.getStatus());
        assertNotNull(fromDb.getRule(), "El contenido de la regla debe estar en MySQL");
        assertNotNull(fromDb.getChunkIds(), "Los chunkIds deben estar registrados en MySQL");
        assertFalse(fromDb.getChunkIds().isBlank(), "chunkIds no debe estar vacío");

        for (String id : fromDb.getChunkIds().split(",")) {
            createdChunkIds.add(id.trim());
        }

        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> dto.getId().equals(l.getEntityId()) && "CREATED".equals(l.getAction()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log CREATED en MySQL");
        assertEquals(TEST_ORG, logs.get(0).getOrgId());
        assertEquals("KnowledgeRule", logs.get(0).getEntityType());
        assertEquals(TEST_CREATED_BY, logs.get(0).getCreatedBy());

        List<KnowledgeChunk> chunks = supabaseClient.searchSimilar(
            new float[1536], TEST_ORG_UUID, null, null, null, 50);
        boolean anyChunkFound = chunks.stream()
            .anyMatch(c -> c.getChunkId() != null && createdChunkIds.contains(c.getChunkId()));
        assertTrue(anyChunkFound, "Debe existir al menos un chunk de esta regla en Supabase");
    }

    // ── B-25: editRule ───────────────────────────────────────────────────────

    @Test
    void editRule_b25_reemplazaChunksYActualizaMySQLYSupabase() {
        CreateKnowledgeRuleRequest req = buildRequest(
            "Contenido inicial para regla de pagos B-25 con suficientes caracteres.");
        KnowledgeRuleDTO created = service.createRule(req);
        createdRuleIds.add(created.getId());

        KnowledgeRule fromDbBefore = ruleRepo.findById(created.getId()).orElseThrow();
        String oldChunkIds = fromDbBefore.getChunkIds();

        KnowledgeRuleDTO updated = service.editRule(created.getId(),
            "Contenido actualizado para regla de pagos B-25 con suficientes caracteres.", null);

        assertEquals(created.getId(), updated.getId());
        assertEquals("ACTIVE", updated.getStatus());

        KnowledgeRule fromDbAfter = ruleRepo.findById(created.getId()).orElseThrow();
        assertNotNull(fromDbAfter.getChunkIds());
        assertFalse(fromDbAfter.getChunkIds().equals(oldChunkIds),
            "Los chunkIds deben actualizarse tras editRule");
        for (String id : fromDbAfter.getChunkIds().split(",")) {
            createdChunkIds.add(id.trim());
        }

        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> created.getId().equals(l.getEntityId()) && "UPDATED".equals(l.getAction()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log UPDATED en MySQL");

        List<KnowledgeChunk> chunks = supabaseClient.searchSimilar(
            new float[1536], TEST_ORG_UUID, null, null, null, 50);
        boolean newChunkFound = chunks.stream()
            .anyMatch(c -> c.getChunkId() != null && createdChunkIds.contains(c.getChunkId()));
        assertTrue(newChunkFound, "Nuevos chunks deben existir en Supabase tras editRule");
    }

    // ── B-25: deleteRule ─────────────────────────────────────────────────────

    @Test
    void deleteRule_b25_marcaObsoleteEnMySQLNoEliminaFisicamenteYAuditaEnMySQL() {
        CreateKnowledgeRuleRequest req = buildRequest(
            "Regla de sesion para B-25 delete test con suficientes caracteres.");
        KnowledgeRuleDTO created = service.createRule(req);
        createdRuleIds.add(created.getId());

        KnowledgeRule fromDbBefore = ruleRepo.findById(created.getId()).orElseThrow();
        for (String id : fromDbBefore.getChunkIds().split(",")) {
            createdChunkIds.add(id.trim());
        }

        service.deleteRule(created.getId());

        assertTrue(ruleRepo.findById(created.getId()).isPresent(),
            "deleteRule es lógico — registro debe seguir en MySQL");

        KnowledgeRule fromDbAfter = ruleRepo.findById(created.getId()).orElseThrow();
        assertEquals("OBSOLETE", fromDbAfter.getStatus(), "Status debe ser OBSOLETE en MySQL");

        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> created.getId().equals(l.getEntityId()) && "DELETED".equals(l.getAction()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log DELETED en MySQL");
        assertEquals(TEST_ORG, logs.get(0).getOrgId());
        assertEquals(TEST_CREATED_BY, logs.get(0).getCreatedBy());
    }

    // ── B-26: listRules ──────────────────────────────────────────────────────

    @Test
    void listRules_b26_retornaReglasDeTodasLosUsuariosSinFiltrarPorCreatedBy() {
        CreateKnowledgeRuleRequest req1 = buildRequest(
            "Regla uno para listado B-26 con suficientes caracteres requeridos.");
        req1.setCreatedBy(10L);
        KnowledgeRuleDTO dto1 = service.createRule(req1);
        createdRuleIds.add(dto1.getId());

        CreateKnowledgeRuleRequest req2 = buildRequest(
            "Regla dos para listado B-26 con suficientes caracteres requeridos.");
        req2.setCreatedBy(20L);
        KnowledgeRuleDTO dto2 = service.createRule(req2);
        createdRuleIds.add(dto2.getId());

        for (Long ruleId : createdRuleIds) {
            ruleRepo.findById(ruleId).ifPresent(r -> {
                if (r.getChunkIds() != null) {
                    for (String id : r.getChunkIds().split(",")) createdChunkIds.add(id.trim());
                }
            });
        }

        // DA-02: sin filtro por created_by — ambas reglas deben aparecer
        KnowledgeRuleListResponse result = service.listRules(TEST_ORG, null, null, null, "ACTIVE",
            PageRequest.of(0, 20));

        List<Long> returnedIds = result.getItems().stream().map(KnowledgeRuleDTO::getId).toList();
        assertTrue(returnedIds.contains(dto1.getId()), "Regla de usuario 10 debe aparecer en listado");
        assertTrue(returnedIds.contains(dto2.getId()), "Regla de usuario 20 debe aparecer en listado");
    }
}
