package com.sqai.strategies.service;

import com.kraken.KrakenHydraApplication;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.model.KnowledgeChunk;
import com.sqai.strategies.repository.RiskAnalysisRepository;
import com.sqai.strategies.repository.RiskAuditLogRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
public class RiskAnalysisServiceB30IntegrationTest {

    @Autowired RiskAnalysisService service;
    @Autowired RiskAnalysisRepository analysisRepo;
    @Autowired RiskAuditLogRepository auditLogRepo;
    @Autowired SupabaseClientImpl supabaseClient;

    // org_id 1 → UUID determinístico que Supabase acepta
    private static final Long TEST_ORG_LONG = 1L;
    private static final String TEST_ORG_UUID =
        String.format("00000000-0000-0000-0000-%012d", TEST_ORG_LONG);
    private static final Long TEST_CREATED_BY = 1L;

    private Long testAnalysisId;

    @BeforeEach
    void setUp() {
        testAnalysisId = null;
    }

    @AfterEach
    void cleanup() {
        if (testAnalysisId == null) return;
        auditLogRepo.findAll().stream()
            .filter(l -> testAnalysisId.equals(l.getEntityId()))
            .forEach(l -> auditLogRepo.deleteById(l.getId()));
        analysisRepo.deleteById(testAnalysisId);
        try {
            supabaseClient.markChunksObsolete(
                List.of("analysis-" + testAnalysisId + "-chunk-0"),
                TEST_ORG_UUID);
        } catch (Exception ignored) {}
    }

    private RiskAnalysis crearAnalisis(String inputDocuments) {
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setOrgId(TEST_ORG_LONG);
        analysis.setCreatedBy(TEST_CREATED_BY);
        analysis.setContext("b30-integration-test");
        analysis.setStatus("GENERADO");
        analysis.setGlobalScore(0);
        analysis.setCreatedAt(LocalDateTime.now());
        analysis.setInputDocuments(inputDocuments);
        RiskAnalysis saved = analysisRepo.save(analysis);
        testAnalysisId = saved.getId();
        return saved;
    }

    @Test
    void accept_newKnowledgeWorthy_persisteEnBDYCreaChunkEnSupabase() {
        RiskAnalysis saved = crearAnalisis("[\"regla de autenticacion multi-factor para B-30\"]");

        RiskAnalysis result = service.accept(saved.getId(), true);

        // V1: status devuelto
        assertEquals("ACEPTADO", result.getStatus());

        // V2: estado persistido en MySQL
        RiskAnalysis fromDb = analysisRepo.findById(saved.getId()).orElseThrow(
            () -> new AssertionError("El análisis debe existir en la BD"));
        assertEquals("ACEPTADO", fromDb.getStatus(), "Status en BD debe ser ACEPTADO");

        // V3: audit log real en MySQL con todos sus campos
        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> saved.getId().equals(l.getEntityId()) && "ACCEPTED".equals(l.getAction()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir registro ACCEPTED en risk_audit_log");
        RiskAuditLog log = logs.get(0);
        assertEquals(TEST_ORG_LONG, log.getOrgId(), "orgId del audit log debe coincidir");
        assertEquals("RiskAnalysis", log.getEntityType());
        assertEquals(TEST_CREATED_BY, log.getCreatedBy());
        assertNotNull(log.getCreatedAt());

        // V4: chunk real en Supabase — verificado con searchSimilar por org UUID
        String expectedChunkId = "analysis-" + saved.getId() + "-chunk-0";
        List<KnowledgeChunk> chunks = supabaseClient.searchSimilar(
            new float[1536], TEST_ORG_UUID, null, null, null, 50);
        KnowledgeChunk chunk = chunks.stream()
            .filter(c -> expectedChunkId.equals(c.getChunkId()))
            .findFirst()
            .orElseThrow(() -> new AssertionError(
                "El chunk " + expectedChunkId + " debe existir en Supabase"));
        assertEquals("regla de autenticacion multi-factor para B-30", chunk.getContent(),
            "El contenido del chunk en Supabase debe coincidir con el inputDocument");
        assertEquals("PREVIOUS_ANALYSIS", chunk.getMetadata().get("source_type"),
            "source_type del chunk debe ser PREVIOUS_ANALYSIS");
    }

    @Test
    void accept_sinKnowledgeWorthy_soloPersisteBDYAuditoria_noTocaSupabase() {
        RiskAnalysis saved = crearAnalisis("[\"dato no relevante para base de conocimiento\"]");

        RiskAnalysis result = service.accept(saved.getId(), false);

        assertEquals("ACEPTADO", result.getStatus());

        // V1: estado en MySQL
        assertEquals("ACEPTADO",
            analysisRepo.findById(saved.getId()).orElseThrow().getStatus(),
            "Status debe ser ACEPTADO en la BD");

        // V2: audit log en MySQL
        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> saved.getId().equals(l.getEntityId()) && "ACCEPTED".equals(l.getAction()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log ACCEPTED en la BD");

        // V3: NO debe existir chunk en Supabase para este análisis
        String forbiddenChunkId = "analysis-" + saved.getId() + "-chunk-0";
        List<KnowledgeChunk> chunks = supabaseClient.searchSimilar(
            new float[1536], TEST_ORG_UUID, null, null, null, 50);
        assertFalse(chunks.stream().anyMatch(c -> forbiddenChunkId.equals(c.getChunkId())),
            "No debe crearse chunk en Supabase cuando newKnowledgeWorthy=false");
    }

    @Test
    void reject_actualizaEnBDYAudita_noInsertaChunkEnSupabase() {
        RiskAnalysis saved = crearAnalisis("[\"documento que sera rechazado\"]");

        RiskAnalysis result = service.reject(saved.getId());

        assertEquals("RECHAZADO", result.getStatus());

        // V1: estado real en MySQL
        assertEquals("RECHAZADO",
            analysisRepo.findById(saved.getId()).orElseThrow().getStatus(),
            "Status debe ser RECHAZADO en la BD");

        // V2: audit log real en MySQL con campos correctos
        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> saved.getId().equals(l.getEntityId()) && "REJECTED".equals(l.getAction()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log REJECTED en la BD");
        RiskAuditLog log = logs.get(0);
        assertEquals(TEST_ORG_LONG, log.getOrgId());
        assertEquals("RiskAnalysis", log.getEntityType());
        assertEquals(TEST_CREATED_BY, log.getCreatedBy());
        assertNotNull(log.getCreatedAt());

        // V3: reject nunca crea chunks en Supabase
        String forbiddenChunkId = "analysis-" + saved.getId() + "-chunk-0";
        List<KnowledgeChunk> chunks = supabaseClient.searchSimilar(
            new float[1536], TEST_ORG_UUID, null, null, null, 50);
        assertFalse(chunks.stream().anyMatch(c -> forbiddenChunkId.equals(c.getChunkId())),
            "reject no debe insertar chunks en Supabase");
    }
}
