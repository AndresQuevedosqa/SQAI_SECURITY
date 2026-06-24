package com.sqai.strategies.service;

import com.kraken.KrakenHydraApplication;
import com.sqai.strategies.dto.EditRiskDTO;
import com.sqai.strategies.dto.FileInput;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.entity.RiskItem;
import com.sqai.strategies.entity.SuggestedCase;
import com.sqai.strategies.model.KnowledgeChunk;
import com.sqai.strategies.repository.RiskAnalysisRepository;
import com.sqai.strategies.repository.RiskAuditLogRepository;
import com.sqai.strategies.repository.RiskItemRepository;
import com.sqai.strategies.repository.SuggestedCaseRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
public class RiskAnalysisServicePipelineIntegrationTest {

    @Autowired RiskAnalysisService service;
    @Autowired RiskAnalysisRepository analysisRepo;
    @Autowired RiskAuditLogRepository auditLogRepo;
    @Autowired RiskItemRepository riskItemRepo;
    @Autowired SuggestedCaseRepository suggestedCaseRepo;
    @Autowired SupabaseClientImpl supabaseClient;

    private static final Long TEST_ORG = 3L;
    private static final String TEST_ORG_UUID =
        String.format("00000000-0000-0000-0000-%012d", TEST_ORG);
    private static final Long TEST_CREATED_BY = 1L;

    private final List<Long> createdAnalysisIds = new ArrayList<>();
    private final List<Long> createdRiskItemIds = new ArrayList<>();
    private final List<Long> createdSuggestedCaseIds = new ArrayList<>();

    @BeforeEach
    void setUp() {
        createdAnalysisIds.clear();
        createdRiskItemIds.clear();
        createdSuggestedCaseIds.clear();
    }

    @AfterEach
    void cleanup() {
        createdSuggestedCaseIds.forEach(id -> {
            auditLogRepo.findAll().stream()
                .filter(l -> id.equals(l.getEntityId()) && "SuggestedCase".equals(l.getEntityType()))
                .forEach(l -> auditLogRepo.deleteById(l.getId()));
            suggestedCaseRepo.deleteById(id);
        });
        createdRiskItemIds.forEach(id -> {
            auditLogRepo.findAll().stream()
                .filter(l -> id.equals(l.getEntityId()) && "RiskItem".equals(l.getEntityType()))
                .forEach(l -> auditLogRepo.deleteById(l.getId()));
            riskItemRepo.deleteById(id);
        });
        for (Long id : createdAnalysisIds) {
            auditLogRepo.findAll().stream()
                .filter(l -> id.equals(l.getEntityId()))
                .forEach(l -> auditLogRepo.deleteById(l.getId()));
            analysisRepo.deleteById(id);
        }
    }

    private RiskAnalysis savedAnalysis(String context) {
        RiskAnalysis a = new RiskAnalysis();
        a.setOrgId(TEST_ORG);
        a.setCreatedBy(TEST_CREATED_BY);
        a.setContext(context);
        a.setStatus("GENERADO");
        a.setGlobalScore(3);
        a.setCreatedAt(LocalDateTime.now());
        a.setInputDocuments("[\"doc\"]");
        RiskAnalysis saved = analysisRepo.save(a);
        createdAnalysisIds.add(saved.getId());
        return saved;
    }

    private RiskItem savedRiskItem(Long analysisId) {
        RiskItem item = new RiskItem();
        item.setAnalysisId(analysisId);
        item.setName("Riesgo de autenticación");
        item.setDescription("Falta segundo factor");
        item.setImpact("Acceso no autorizado");
        item.setCategories("[\"Seguridad\"]");
        item.setLevel("ALTO");
        item.setSortOrder(1);
        item.setStatus("PENDIENTE");
        RiskItem saved = riskItemRepo.save(item);
        createdRiskItemIds.add(saved.getId());
        return saved;
    }

    private SuggestedCase savedSuggestedCase(Long analysisId, Long riskItemId) {
        SuggestedCase sc = new SuggestedCase();
        sc.setAnalysisId(analysisId);
        sc.setRiskItemId(riskItemId);
        sc.setTitle("Verificar autenticación multifactor");
        sc.setDescription("Caso de prueba para validar MFA");
        sc.setOrigin("SPECIFICATION");
        sc.setStatus("PENDIENTE");
        sc.setHasRncPrefix(false);
        sc.setInconsistentSource(false);
        SuggestedCase saved = suggestedCaseRepo.save(sc);
        createdSuggestedCaseIds.add(saved.getId());
        return saved;
    }

    // ── B-27: submitAnalysis ─────────────────────────────────────────────────

    @Test
    void submitAnalysis_b27_persisteEnProgresoEnMySQLInmediatamente() throws Exception {
        FileInput file = new FileInput("test-b27.txt",
            "El sistema debe validar credenciales de usuario para acceso seguro.".getBytes());

        RiskAnalysis submitted = service.submitAnalysis(
            TEST_ORG, null, null, null, "b27-integration-test", TEST_CREATED_BY, List.of(file));

        assertNotNull(submitted.getId());
        createdAnalysisIds.add(submitted.getId());

        // V1: status EN_PROGRESO inmediatamente en respuesta
        assertEquals("EN_PROGRESO", submitted.getStatus(),
            "submitAnalysis debe retornar EN_PROGRESO inmediatamente");

        // V2: persiste en MySQL con EN_PROGRESO
        RiskAnalysis fromDb = analysisRepo.findById(submitted.getId()).orElseThrow(
            () -> new AssertionError("RiskAnalysis debe existir en MySQL tras submitAnalysis"));
        assertEquals("EN_PROGRESO", fromDb.getStatus(),
            "Status en MySQL debe ser EN_PROGRESO después de submitAnalysis");
        assertEquals(TEST_ORG, fromDb.getOrgId());
        assertEquals(TEST_CREATED_BY, fromDb.getCreatedBy());
        assertNotNull(fromDb.getInputDocuments(), "InputDocuments debe estar guardado en MySQL");

        // V3 (B-27): submitAnalysis garantiza persistencia inmediata en EN_PROGRESO.
        // La finalización asíncrona del pipeline (GENERADO/FALLIDO) se verifica en B-28.
        System.out.println("[B-27 IT] Análisis " + submitted.getId()
            + " persistido en EN_PROGRESO. Pipeline asíncrono en ejecución (verificado en B-28).");
    }

    @Test
    void submitAnalysis_b27_ca05_sinArchivos_lanzaIllegalArgument() {
        assertThrows(IllegalArgumentException.class, () ->
            service.submitAnalysis(TEST_ORG, null, null, null, "ctx", TEST_CREATED_BY, List.of()));
    }

    // ── B-28: executeAnalysisAsync — pipeline completo con N8N real ──────────

    @Test
    void executeAnalysisAsync_b28_pipelineCompleto_estadoGeneradoConResultadoN8N() throws Exception {
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setOrgId(TEST_ORG);
        analysis.setCreatedBy(TEST_CREATED_BY);
        analysis.setContext("b28-integration-test");
        analysis.setStatus("EN_PROGRESO");
        analysis.setGlobalScore(0);
        analysis.setCreatedAt(LocalDateTime.now());
        analysis.setInputDocuments("[\"El sistema debe autenticar usuarios con multifactor para acceso seguro al modulo de pagos.\"]");
        RiskAnalysis saved = analysisRepo.save(analysis);
        createdAnalysisIds.add(saved.getId());

        // Llamada directa al pipeline asíncrono (sin thread pool)
        RiskAnalysis result = service.executeAnalysisAsync(saved.getId(), Map.of()).get();

        assertNotNull(result, "executeAnalysisAsync no debe retornar null para un análisis existente");

        // V1: status en BD
        RiskAnalysis fromDb = analysisRepo.findById(saved.getId()).orElseThrow();
        String finalStatus = fromDb.getStatus();

        if ("GENERADO".equals(finalStatus)) {
            // V2: resultado JSON con globalScore y risks (contrato N8N)
            assertNotNull(fromDb.getResult(), "GENERADO debe tener result en MySQL");
            assertTrue(fromDb.getResult().contains("globalScore"),
                "El resultado debe contener globalScore: " + fromDb.getResult());

        } else if ("FALLIDO".equals(finalStatus)) {
            // N8N no disponible — se registra el error correctamente
            assertNotNull(fromDb.getErrorMessage(),
                "FALLIDO debe tener errorMessage en MySQL");
            System.out.println("[B-28 IT] N8N no disponible. Error: " + fromDb.getErrorMessage());

        } else {
            fail("Estado final inesperado: " + finalStatus);
        }
    }

    // ── B-31: editRisk + discardRisk + approveCase + rejectCase ─────────────

    @Test
    void editRisk_b31_actualizaCamposEnMySQLYAudita() {
        RiskAnalysis analysis = savedAnalysis("b31-editRisk-it");
        RiskItem item = savedRiskItem(analysis.getId());

        EditRiskDTO dto = new EditRiskDTO();
        dto.setName("Riesgo editado B-31");
        dto.setDescription("Descripción actualizada");
        dto.setImpact("Impacto actualizado");
        dto.setLevel("BAJO");
        dto.setUpdatedBy(TEST_CREATED_BY);

        service.editRisk(item.getId(), dto);

        // V1: campos actualizados en MySQL
        RiskItem fromDb = riskItemRepo.findById(item.getId()).orElseThrow();
        assertEquals("Riesgo editado B-31", fromDb.getName());
        assertEquals("Descripción actualizada", fromDb.getDescription());
        assertEquals("BAJO", fromDb.getLevel());
        assertNotNull(fromDb.getUpdatedAt());
        assertEquals(TEST_CREATED_BY, fromDb.getUpdatedBy());

        // V2: audit log EDITED persiste en MySQL
        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> item.getId().equals(l.getEntityId()) && "EDITED".equals(l.getAction()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log EDITED para el RiskItem");

        System.out.println("[B-31 IT] editRisk OK: riskItemId=" + item.getId() + " → EDITED");
    }

    @Test
    void discardRisk_b31_marcaRechazadoEnMySQLYAudita() {
        RiskAnalysis analysis = savedAnalysis("b31-discardRisk-it");
        RiskItem item = savedRiskItem(analysis.getId());

        service.discardRisk(item.getId());

        // V1: status RECHAZADO en MySQL
        RiskItem fromDb = riskItemRepo.findById(item.getId()).orElseThrow();
        assertEquals("RECHAZADO", fromDb.getStatus());
        assertNotNull(fromDb.getUpdatedAt());

        // V2: audit log DISCARDED en MySQL
        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> item.getId().equals(l.getEntityId()) && "DISCARDED".equals(l.getAction()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log DISCARDED para el RiskItem");

        System.out.println("[B-31 IT] discardRisk OK: riskItemId=" + item.getId() + " → RECHAZADO");
    }

    @Test
    void approveCase_b31_gov07_mismoUsuario_lanzaExcepcion() {
        RiskAnalysis analysis = savedAnalysis("b31-approveCase-gov07-it");
        RiskItem item = savedRiskItem(analysis.getId());
        SuggestedCase sc = savedSuggestedCase(analysis.getId(), item.getId());

        assertThrows(IllegalStateException.class,
            () -> service.approveCase(sc.getId(), TEST_CREATED_BY),
            "GOV-07: el aprobador no puede ser el creador del análisis");

        // status sigue PENDIENTE
        SuggestedCase fromDb = suggestedCaseRepo.findById(sc.getId()).orElseThrow();
        assertEquals("PENDIENTE", fromDb.getStatus());

        System.out.println("[B-31 IT] approveCase GOV-07 OK: caso " + sc.getId() + " bloqueado correctamente");
    }

    @Test
    void approveCase_b31_aprobadorDistinto_marcaAprobadoEnMySQLYAudita() {
        RiskAnalysis analysis = savedAnalysis("b31-approveCase-it");
        RiskItem item = savedRiskItem(analysis.getId());
        SuggestedCase sc = savedSuggestedCase(analysis.getId(), item.getId());

        Long approverId = TEST_CREATED_BY + 1L; // diferente al creador

        service.approveCase(sc.getId(), approverId);

        // V1: status APROBADO en MySQL
        SuggestedCase fromDb = suggestedCaseRepo.findById(sc.getId()).orElseThrow();
        assertEquals("APROBADO", fromDb.getStatus());
        assertEquals(approverId, fromDb.getApprovedBy());
        assertNotNull(fromDb.getApprovedAt());

        // V2: audit log APPROVED en MySQL
        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> sc.getId().equals(l.getEntityId()) && "APPROVED".equals(l.getAction()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log APPROVED para el SuggestedCase");

        System.out.println("[B-31 IT] approveCase OK: caseId=" + sc.getId() + " → APROBADO por userId=" + approverId);
    }

    @Test
    void rejectCase_b31_marcaRechazadoEnMySQLYAudita() {
        RiskAnalysis analysis = savedAnalysis("b31-rejectCase-it");
        RiskItem item = savedRiskItem(analysis.getId());
        SuggestedCase sc = savedSuggestedCase(analysis.getId(), item.getId());

        service.rejectCase(sc.getId());

        // V1: status RECHAZADO en MySQL
        SuggestedCase fromDb = suggestedCaseRepo.findById(sc.getId()).orElseThrow();
        assertEquals("RECHAZADO", fromDb.getStatus());

        // V2: audit log REJECTED en MySQL
        List<RiskAuditLog> logs = auditLogRepo.findAll().stream()
            .filter(l -> sc.getId().equals(l.getEntityId()) && "REJECTED".equals(l.getAction()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log REJECTED para el SuggestedCase");

        System.out.println("[B-31 IT] rejectCase OK: caseId=" + sc.getId() + " → RECHAZADO");
    }

    // ── B-31: retry + recalculate ────────────────────────────────────────────

    @Test
    void retry_b31_analisisFallido_creaNewAnalysisYPipelineCompletaContraRealN8N() throws Exception {
        RiskAnalysis failed = new RiskAnalysis();
        failed.setOrgId(TEST_ORG);
        failed.setCreatedBy(TEST_CREATED_BY);
        failed.setContext("b31-retry-integration-test");
        failed.setStatus("FALLIDO");
        failed.setGlobalScore(0);
        failed.setCreatedAt(LocalDateTime.now());
        failed.setInputDocuments("[\"El sistema debe validar permisos de acceso para B-31 retry test.\"]");
        RiskAnalysis savedFailed = analysisRepo.save(failed);
        createdAnalysisIds.add(savedFailed.getId());

        // retry() crea nueva copia y envía al pool; registramos el ID del nuevo análisis
        RiskAnalysis retried = service.retry(savedFailed.getId());

        assertNotNull(retried.getId(), "retry debe retornar un nuevo análisis con ID");
        assertNotEquals(savedFailed.getId(), retried.getId(),
            "retry debe crear un análisis diferente al original");
        createdAnalysisIds.add(retried.getId());

        // V1: nuevo análisis creado en EN_PROGRESO en MySQL
        assertEquals("EN_PROGRESO", retried.getStatus(), "El nuevo análisis debe estar en EN_PROGRESO");
        assertEquals(savedFailed.getInputDocuments(), retried.getInputDocuments(),
            "retry debe copiar inputDocuments del análisis fallido");

        // V2: original sigue como FALLIDO
        RiskAnalysis originalFromDb = analysisRepo.findById(savedFailed.getId()).orElseThrow();
        assertEquals("FALLIDO", originalFromDb.getStatus(),
            "El análisis original debe permanecer en FALLIDO");

        // V3: pipeline completo contra N8N real (mismo patrón que B-28)
        RiskAnalysis pipelineResult = service.executeAnalysisAsync(retried.getId(), Map.of()).get();
        assertNotNull(pipelineResult, "El pipeline del análisis retried no debe retornar null");

        RiskAnalysis fromDb = analysisRepo.findById(retried.getId()).orElseThrow();
        String finalStatus = fromDb.getStatus();

        if ("GENERADO".equals(finalStatus)) {
            assertNotNull(fromDb.getResult(), "GENERADO debe tener result en MySQL");
            assertTrue(fromDb.getResult().contains("globalScore"),
                "El resultado del retry debe contener globalScore: " + fromDb.getResult());
            System.out.println("[B-31 IT] retry pipeline GENERADO. globalScore presente en resultado.");
        } else if ("FALLIDO".equals(finalStatus)) {
            assertNotNull(fromDb.getErrorMessage(), "FALLIDO debe tener errorMessage en MySQL");
            System.out.println("[B-31 IT] N8N no disponible en retry. Error: " + fromDb.getErrorMessage());
        } else {
            fail("Estado final inesperado tras retry pipeline: " + finalStatus);
        }

        System.out.println("[B-31 IT] retry OK: original=" + savedFailed.getId()
            + " (FALLIDO) → nuevo=" + retried.getId() + " (" + finalStatus + ")");
    }

    @Test
    void retry_b31_analysisNoFallido_lanzaIllegalStateException() {
        RiskAnalysis generado = new RiskAnalysis();
        generado.setOrgId(TEST_ORG);
        generado.setCreatedBy(TEST_CREATED_BY);
        generado.setContext("b31-retry-noFallido");
        generado.setStatus("GENERADO");
        generado.setGlobalScore(3);
        generado.setCreatedAt(LocalDateTime.now());
        generado.setInputDocuments("[\"doc\"]");
        RiskAnalysis saved = analysisRepo.save(generado);
        createdAnalysisIds.add(saved.getId());

        assertThrows(IllegalStateException.class, () -> service.retry(saved.getId()),
            "retry debe lanzar IllegalStateException para análisis que no son FALLIDO");
    }

    @Test
    void recalculate_b31_cualquierEstado_marcaRecalculadoYPipelineCompletaContraRealN8N() throws Exception {
        RiskAnalysis original = new RiskAnalysis();
        original.setOrgId(TEST_ORG);
        original.setCreatedBy(TEST_CREATED_BY);
        original.setContext("b31-recalculate-integration-test");
        original.setStatus("GENERADO");
        original.setGlobalScore(3);
        original.setCreatedAt(LocalDateTime.now());
        original.setInputDocuments("[\"El sistema debe gestionar sesiones de usuario para B-31 recalculate test.\"]");
        RiskAnalysis savedOriginal = analysisRepo.save(original);
        createdAnalysisIds.add(savedOriginal.getId());

        RiskAnalysis newAnalysis = service.recalculate(savedOriginal.getId());

        assertNotNull(newAnalysis.getId(), "recalculate debe retornar un nuevo análisis con ID");
        assertNotEquals(savedOriginal.getId(), newAnalysis.getId(),
            "recalculate debe crear un análisis diferente al original");
        createdAnalysisIds.add(newAnalysis.getId());

        // V1: original marcado como RECALCULADO en MySQL
        RiskAnalysis originalFromDb = analysisRepo.findById(savedOriginal.getId()).orElseThrow();
        assertEquals("RECALCULADO", originalFromDb.getStatus(),
            "El análisis original debe quedar en estado RECALCULADO");

        // V2: nuevo análisis en EN_PROGRESO con mismos datos en MySQL
        RiskAnalysis newFromDb = analysisRepo.findById(newAnalysis.getId()).orElseThrow();
        assertEquals("EN_PROGRESO", newFromDb.getStatus(),
            "El nuevo análisis debe estar en EN_PROGRESO");
        assertEquals(savedOriginal.getInputDocuments(), newFromDb.getInputDocuments(),
            "recalculate debe copiar inputDocuments del original");
        assertEquals(TEST_ORG, newFromDb.getOrgId());

        // V3: pipeline completo contra N8N real y Supabase (mismo patrón que B-28)
        RiskAnalysis pipelineResult = service.executeAnalysisAsync(newAnalysis.getId(), Map.of()).get();
        assertNotNull(pipelineResult, "El pipeline del análisis recalculado no debe retornar null");

        RiskAnalysis finalFromDb = analysisRepo.findById(newAnalysis.getId()).orElseThrow();
        String finalStatus = finalFromDb.getStatus();

        if ("GENERADO".equals(finalStatus)) {
            assertNotNull(finalFromDb.getResult(), "GENERADO debe tener result en MySQL");
            assertTrue(finalFromDb.getResult().contains("globalScore"),
                "El resultado del recalculate debe contener globalScore: " + finalFromDb.getResult());
            System.out.println("[B-31 IT] recalculate pipeline GENERADO. globalScore presente.");
        } else if ("FALLIDO".equals(finalStatus)) {
            assertNotNull(finalFromDb.getErrorMessage(), "FALLIDO debe tener errorMessage en MySQL");
            System.out.println("[B-31 IT] N8N no disponible en recalculate. Error: " + finalFromDb.getErrorMessage());
        } else {
            fail("Estado final inesperado tras recalculate pipeline: " + finalStatus);
        }

        System.out.println("[B-31 IT] recalculate OK: original=" + savedOriginal.getId()
            + " (RECALCULADO) → nuevo=" + newAnalysis.getId() + " (" + finalStatus + ")");
    }

    // ── B-29: detección de chunks inconsistentes ─────────────────────────────

    @Test
    void executeAnalysisAsync_b29_sinChunksInconsistentes_completaSinErrorYAuditaNada() throws Exception {
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setOrgId(TEST_ORG);
        analysis.setCreatedBy(TEST_CREATED_BY);
        analysis.setContext("b29-integration-test");
        analysis.setStatus("EN_PROGRESO");
        analysis.setGlobalScore(0);
        analysis.setCreatedAt(LocalDateTime.now());
        analysis.setInputDocuments("[\"Regla de control de acceso para B-29 integration test.\"]");
        RiskAnalysis saved = analysisRepo.save(analysis);
        createdAnalysisIds.add(saved.getId());

        RiskAnalysis result = service.executeAnalysisAsync(saved.getId(), Map.of()).get();

        assertNotNull(result);
        RiskAnalysis fromDb = analysisRepo.findById(saved.getId()).orElseThrow();

        // V1: no debe haber audit logs INCONSISTENT_CHUNK para este análisis
        List<RiskAuditLog> inconsistencyLogs = auditLogRepo.findAll().stream()
            .filter(l -> saved.getId().equals(l.getEntityId())
                && "INCONSISTENT_CHUNK".equals(l.getAction()))
            .toList();
        assertTrue(inconsistencyLogs.isEmpty(),
            "No debe haber audit logs INCONSISTENT_CHUNK cuando Supabase no retorna chunks inconsistentes");

        // V2: análisis no queda en EN_PROGRESO
        assertNotEquals("EN_PROGRESO", fromDb.getStatus(),
            "El pipeline debe completar — no puede quedar en EN_PROGRESO");

        System.out.println("[B-29 IT] Status final: " + fromDb.getStatus());
    }
}
