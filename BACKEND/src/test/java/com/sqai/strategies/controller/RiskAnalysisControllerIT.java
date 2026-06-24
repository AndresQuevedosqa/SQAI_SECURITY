package com.sqai.strategies.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.KrakenHydraApplication;
import com.kraken.services.v1.AclService;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.RiskItem;
import com.sqai.strategies.entity.SuggestedCase;
import com.sqai.strategies.repository.RiskAnalysisRepository;
import com.sqai.strategies.repository.RiskAuditLogRepository;
import com.sqai.strategies.repository.RiskItemRepository;
import com.sqai.strategies.repository.SuggestedCaseRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * B-35: Tests de integración del RiskAnalysisController — MockMvc contra contexto Spring real + MySQL.
 *
 * Comportamiento verificado:
 * - POST multipart → 202 + {analysisId, status=EN_PROGRESO, startedAt, timeoutAt, pollUrl}
 * - GET /{id} EN_PROGRESO → 200 + shape con startedAt/timeoutAt/pollUrl
 * - GET /{id} GENERADO → 200 + shape con globalScore/knowledgeAlert
 * - GET /{id} FALLIDO → 200 + shape con errorMessage
 * - GET / historial → 200 + estructura paginada
 * - PATCH /{id}/status ACCEPT → 200 + ACEPTADO
 * - PATCH /{id}/status REJECT → 200 + RECHAZADO
 * - POST /{id}/retry → 202 + {newAnalysisId, previousAnalysisId}
 * - POST /{id}/recalculate → 202 + {newAnalysisId, previousAnalysisNewStatus=RECALCULADO}
 * - PATCH /{id}/risks/{riskId} EDIT → 200 + {riskId, status}
 * - PATCH /{id}/risks/{riskId} DISCARD → 200 + RECHAZADO
 * - PATCH /{id}/cases/{caseId} REJECT → 200 + RECHAZADO
 * - PATCH /{id}/status acción inválida → 400 VALIDATION_ERROR
 * - GET /{id inexistente} → 404
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc(addFilters = false)
class RiskAnalysisControllerIT {

    @Autowired private MockMvc mockMvc;
    @Autowired private RiskAnalysisRepository analysisRepository;
    @Autowired private RiskAuditLogRepository auditLogRepository;
    @Autowired private RiskItemRepository riskItemRepository;
    @Autowired private SuggestedCaseRepository suggestedCaseRepository;
    @Autowired private ObjectMapper objectMapper;
    @MockitoBean private AclService aclService;

    private final List<Long> analysisToDelete = new ArrayList<>();
    private final List<Long> riskItemsToDelete = new ArrayList<>();
    private final List<Long> casesToDelete = new ArrayList<>();

    @BeforeEach
    void setUp() {
        analysisToDelete.clear();
        riskItemsToDelete.clear();
        casesToDelete.clear();
        when(aclService.hasAnyPermission(any())).thenReturn(true);
        when(aclService.hasAllPermissions(any())).thenReturn(true);
    }

    @AfterEach
    void cleanup() {
        casesToDelete.forEach(id -> {
            auditLogRepository.findAll().stream()
                .filter(l -> id.equals(l.getEntityId()) && "SuggestedCase".equals(l.getEntityType()))
                .forEach(l -> auditLogRepository.deleteById(l.getId()));
            suggestedCaseRepository.deleteById(id);
        });
        riskItemsToDelete.forEach(id -> {
            auditLogRepository.findAll().stream()
                .filter(l -> id.equals(l.getEntityId()) && "RiskItem".equals(l.getEntityType()))
                .forEach(l -> auditLogRepository.deleteById(l.getId()));
            riskItemRepository.deleteById(id);
        });
        analysisToDelete.forEach(id -> {
            auditLogRepository.findAll().stream()
                .filter(l -> id.equals(l.getEntityId()) && "RiskAnalysis".equals(l.getEntityType()))
                .forEach(l -> auditLogRepository.deleteById(l.getId()));
            analysisRepository.deleteById(id);
        });
    }

    // ── POST multipart ───────────────────────────────────────────────────────

    @Test
    void submit_b35_multipart_devuelve202ConPollUrl() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "files", "test-doc.txt", "text/plain",
                "Documento de prueba para análisis de riesgo B-35 con contenido de texto suficiente.".getBytes());

        MvcResult result = mockMvc.perform(multipart("/api/v1/risk-analysis")
                .file(file)
                .param("orgId", "1")
                .param("createdBy", "1"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.analysisId").isNumber())
                .andExpect(jsonPath("$.status").value("EN_PROGRESO"))
                .andExpect(jsonPath("$.startedAt").exists())
                .andExpect(jsonPath("$.timeoutAt").exists())
                .andExpect(jsonPath("$.pollUrl").exists())
                .andReturn();

        Long id = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("analysisId").asLong();
        analysisToDelete.add(id);

        System.out.println("[B-35 IT] POST multipart → 202, analysisId=" + id);
    }

    // ── GET /{id} por status ─────────────────────────────────────────────────

    @Test
    void getById_b35_enProgreso_devuelve200ConPollShape() throws Exception {
        RiskAnalysis a = buildAnalysis("EN_PROGRESO");
        RiskAnalysis saved = analysisRepository.save(a);
        analysisToDelete.add(saved.getId());

        mockMvc.perform(get("/api/v1/risk-analysis/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analysisId").value(saved.getId()))
                .andExpect(jsonPath("$.status").value("EN_PROGRESO"))
                .andExpect(jsonPath("$.startedAt").exists())
                .andExpect(jsonPath("$.timeoutAt").exists())
                .andExpect(jsonPath("$.pollUrl").exists());

        System.out.println("[B-35 IT] GET /" + saved.getId() + " EN_PROGRESO → shape correcto");
    }

    @Test
    void getById_b35_generado_devuelve200ConScoreShape() throws Exception {
        RiskAnalysis a = buildAnalysis("GENERADO");
        a.setGlobalScore(75);
        RiskAnalysis saved = analysisRepository.save(a);
        analysisToDelete.add(saved.getId());

        mockMvc.perform(get("/api/v1/risk-analysis/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analysisId").value(saved.getId()))
                .andExpect(jsonPath("$.status").value("GENERADO"))
                .andExpect(jsonPath("$.globalScore").value(75));

        System.out.println("[B-35 IT] GET /" + saved.getId() + " GENERADO → shape correcto");
    }

    @Test
    void getById_b35_fallido_devuelve200ConErrorShape() throws Exception {
        RiskAnalysis a = buildAnalysis("FALLIDO");
        a.setErrorMessage("Timeout al llamar N8N");
        RiskAnalysis saved = analysisRepository.save(a);
        analysisToDelete.add(saved.getId());

        mockMvc.perform(get("/api/v1/risk-analysis/" + saved.getId()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analysisId").value(saved.getId()))
                .andExpect(jsonPath("$.status").value("FALLIDO"))
                .andExpect(jsonPath("$.errorMessage").exists());

        System.out.println("[B-35 IT] GET /" + saved.getId() + " FALLIDO → shape correcto");
    }

    @Test
    void getById_b35_notFound_devuelve404() throws Exception {
        mockMvc.perform(get("/api/v1/risk-analysis/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("RULE_NOT_FOUND"));

        System.out.println("[B-35 IT] GET /999999 → 404");
    }

    // ── GET historial ────────────────────────────────────────────────────────

    @Test
    void list_b35_historialPaginado_devuelve200() throws Exception {
        RiskAnalysis a = buildAnalysis("GENERADO");
        RiskAnalysis saved = analysisRepository.save(a);
        analysisToDelete.add(saved.getId());

        mockMvc.perform(get("/api/v1/risk-analysis")
                .param("orgId", "1")
                .param("page", "0")
                .param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray())
                .andExpect(jsonPath("$.total").isNumber())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(10));

        System.out.println("[B-35 IT] GET / historial → 200 paginado");
    }

    // ── PATCH /{id}/status ───────────────────────────────────────────────────

    @Test
    void patchStatus_b35_accept_devuelveAceptado() throws Exception {
        RiskAnalysis a = buildAnalysis("GENERADO");
        RiskAnalysis saved = analysisRepository.save(a);
        analysisToDelete.add(saved.getId());

        String body = """
                { "action": "ACCEPT", "newKnowledgeWorthy": false }
                """;

        mockMvc.perform(patch("/api/v1/risk-analysis/" + saved.getId() + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.analysisId").value(saved.getId()))
                .andExpect(jsonPath("$.status").value("ACEPTADO"))
                .andExpect(jsonPath("$.updatedAt").exists());

        System.out.println("[B-35 IT] PATCH /" + saved.getId() + "/status ACCEPT → ACEPTADO");
    }

    @Test
    void patchStatus_b35_reject_devuelveRechazado() throws Exception {
        RiskAnalysis a = buildAnalysis("GENERADO");
        RiskAnalysis saved = analysisRepository.save(a);
        analysisToDelete.add(saved.getId());

        String body = """
                { "action": "REJECT" }
                """;

        mockMvc.perform(patch("/api/v1/risk-analysis/" + saved.getId() + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECHAZADO"));

        System.out.println("[B-35 IT] PATCH /" + saved.getId() + "/status REJECT → RECHAZADO");
    }

    @Test
    void patchStatus_b35_accionInvalida_devuelve400() throws Exception {
        RiskAnalysis a = buildAnalysis("GENERADO");
        RiskAnalysis saved = analysisRepository.save(a);
        analysisToDelete.add(saved.getId());

        String body = """
                { "action": "INVALID_ACTION" }
                """;

        mockMvc.perform(patch("/api/v1/risk-analysis/" + saved.getId() + "/status")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        System.out.println("[B-35 IT] PATCH /status INVALID_ACTION → 400 VALIDATION_ERROR");
    }

    // ── POST retry ───────────────────────────────────────────────────────────

    @Test
    void retry_b35_analisisFallido_devuelve202NuevoAnalysis() throws Exception {
        RiskAnalysis a = buildAnalysis("FALLIDO");
        a.setInputDocuments("[\"texto de prueba para retry\"]");
        RiskAnalysis saved = analysisRepository.save(a);
        analysisToDelete.add(saved.getId());

        MvcResult result = mockMvc.perform(post("/api/v1/risk-analysis/" + saved.getId() + "/retry"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.previousAnalysisId").value(saved.getId()))
                .andExpect(jsonPath("$.newAnalysisId").isNumber())
                .andExpect(jsonPath("$.status").value("EN_PROGRESO"))
                .andExpect(jsonPath("$.pollUrl").exists())
                .andReturn();

        Long newId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("newAnalysisId").asLong();
        analysisToDelete.add(newId);

        System.out.println("[B-35 IT] POST /" + saved.getId() + "/retry → 202, newAnalysisId=" + newId);
    }

    @Test
    void retry_b35_analisisNoFallido_devuelve409() throws Exception {
        RiskAnalysis a = buildAnalysis("GENERADO");
        RiskAnalysis saved = analysisRepository.save(a);
        analysisToDelete.add(saved.getId());

        mockMvc.perform(post("/api/v1/risk-analysis/" + saved.getId() + "/retry"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INVALID_STATE"));

        System.out.println("[B-35 IT] POST /" + saved.getId() + "/retry (GENERADO) → 409 INVALID_STATE");
    }

    // ── POST recalculate ─────────────────────────────────────────────────────

    @Test
    void recalculate_b35_devuelve202ConNuevoAnalysis() throws Exception {
        RiskAnalysis a = buildAnalysis("GENERADO");
        a.setInputDocuments("[\"texto para recalcular\"]");
        RiskAnalysis saved = analysisRepository.save(a);
        analysisToDelete.add(saved.getId());

        MvcResult result = mockMvc.perform(post("/api/v1/risk-analysis/" + saved.getId() + "/recalculate"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.previousAnalysisId").value(saved.getId()))
                .andExpect(jsonPath("$.newAnalysisId").isNumber())
                .andExpect(jsonPath("$.previousAnalysisNewStatus").value("RECALCULADO"))
                .andExpect(jsonPath("$.status").value("EN_PROGRESO"))
                .andExpect(jsonPath("$.pollUrl").exists())
                .andReturn();

        Long newId = objectMapper.readTree(result.getResponse().getContentAsString())
                .get("newAnalysisId").asLong();
        analysisToDelete.add(newId);

        System.out.println("[B-35 IT] POST /" + saved.getId() + "/recalculate → 202, newAnalysisId=" + newId);
    }

    // ── PATCH risks ──────────────────────────────────────────────────────────

    @Test
    void patchRisk_b35_edit_actualizaCamposYDevuelve200() throws Exception {
        RiskAnalysis a = buildAnalysis("GENERADO");
        RiskAnalysis savedAnalysis = analysisRepository.save(a);
        analysisToDelete.add(savedAnalysis.getId());

        RiskItem risk = buildRiskItem(savedAnalysis.getId());
        RiskItem savedRisk = riskItemRepository.save(risk);
        riskItemsToDelete.add(savedRisk.getId());

        String body = """
                {
                  "action": "EDIT",
                  "name": "Riesgo editado B-35",
                  "impact": "Impacto alto editado",
                  "level": "ALTO",
                  "updatedBy": 1
                }
                """;

        mockMvc.perform(patch("/api/v1/risk-analysis/" + savedAnalysis.getId() + "/risks/" + savedRisk.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riskId").value(savedRisk.getId()))
                .andExpect(jsonPath("$.status").value("ACTIVO"))
                .andExpect(jsonPath("$.updatedBy").value(1))
                .andExpect(jsonPath("$.updatedAt").exists());

        System.out.println("[B-35 IT] PATCH /risks/" + savedRisk.getId() + " EDIT → 200");
    }

    @Test
    void patchRisk_b35_discard_marcaRechazado() throws Exception {
        RiskAnalysis a = buildAnalysis("GENERADO");
        RiskAnalysis savedAnalysis = analysisRepository.save(a);
        analysisToDelete.add(savedAnalysis.getId());

        RiskItem risk = buildRiskItem(savedAnalysis.getId());
        RiskItem savedRisk = riskItemRepository.save(risk);
        riskItemsToDelete.add(savedRisk.getId());

        String body = """
                { "action": "DISCARD", "updatedBy": 1 }
                """;

        mockMvc.perform(patch("/api/v1/risk-analysis/" + savedAnalysis.getId() + "/risks/" + savedRisk.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.riskId").value(savedRisk.getId()))
                .andExpect(jsonPath("$.status").value("RECHAZADO"));

        System.out.println("[B-35 IT] PATCH /risks/" + savedRisk.getId() + " DISCARD → RECHAZADO");
    }

    // ── PATCH cases ──────────────────────────────────────────────────────────

    @Test
    void patchCase_b35_reject_marcaRechazado() throws Exception {
        RiskAnalysis a = buildAnalysis("GENERADO");
        RiskAnalysis savedAnalysis = analysisRepository.save(a);
        analysisToDelete.add(savedAnalysis.getId());

        SuggestedCase sc = buildSuggestedCase(savedAnalysis.getId());
        SuggestedCase savedCase = suggestedCaseRepository.save(sc);
        casesToDelete.add(savedCase.getId());

        String body = """
                { "action": "REJECT" }
                """;

        mockMvc.perform(patch("/api/v1/risk-analysis/" + savedAnalysis.getId() + "/cases/" + savedCase.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.caseId").value(savedCase.getId()))
                .andExpect(jsonPath("$.status").value("RECHAZADO"));

        System.out.println("[B-35 IT] PATCH /cases/" + savedCase.getId() + " REJECT → RECHAZADO");
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private RiskAnalysis buildAnalysis(String status) {
        RiskAnalysis a = new RiskAnalysis();
        a.setOrgId(1L);
        a.setContext("org-1");
        a.setGlobalScore(0);
        a.setCreatedBy(1L);
        a.setCreatedAt(LocalDateTime.now());
        a.setStatus(status);
        a.setKnowledgeAlert(false);
        return a;
    }

    private RiskItem buildRiskItem(Long analysisId) {
        RiskItem r = new RiskItem();
        r.setAnalysisId(analysisId);
        r.setName("Riesgo inicial B-35");
        r.setDescription("Descripción del riesgo de prueba B-35");
        r.setImpact("Impacto medio de prueba");
        r.setCategories("[\"seguridad\"]");
        r.setLevel("MEDIO");
        r.setSortOrder(1);
        r.setStatus("ACTIVO");
        return r;
    }

    private SuggestedCase buildSuggestedCase(Long analysisId) {
        SuggestedCase sc = new SuggestedCase();
        sc.setAnalysisId(analysisId);
        sc.setTitle("Caso sugerido de prueba B-35");
        sc.setDescription("Descripción del caso sugerido de prueba para B-35 controller IT");
        sc.setHasRncPrefix(false);
        sc.setOrigin("AI");
        sc.setInconsistentSource(false);
        sc.setStatus("PENDIENTE");
        return sc;
    }
}
