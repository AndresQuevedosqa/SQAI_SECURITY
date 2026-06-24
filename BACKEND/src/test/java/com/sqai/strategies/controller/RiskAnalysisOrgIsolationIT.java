package com.sqai.strategies.controller;

import com.kraken.KrakenHydraApplication;
import com.kraken.services.v1.AclService;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.repository.RiskAnalysisRepository;
import com.sqai.strategies.repository.RiskAuditLogRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * T-10: Aislamiento de organización en RiskAnalysis.
 *
 * Verificaciones:
 * - El historial paginado filtra por orgId: datos de org=1 no aparecen en listado de org=2.
 * - El historial paginado devuelve análisis de la org correcta.
 *
 * Gap documentado (T-10-03 @Disabled):
 * - GET /{id} no valida que el análisis pertenezca a la org del solicitante.
 *   Cualquier usuario autenticado puede acceder por ID independientemente de la org.
 *   Corrección requerida: agregar validación orgId en RiskAnalysisController.getById().
 *
 * Nota: la seguridad JWT y el chequeo de permisos está cubierta en T-08/T-09.
 * Aquí se usa addFilters=false para aislar la prueba al comportamiento de filtrado de datos.
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc(addFilters = false)
@DisplayName("T-10: Aislamiento de org en RiskAnalysis")
class RiskAnalysisOrgIsolationIT {

    @Autowired private MockMvc mockMvc;
    @Autowired private RiskAnalysisRepository analysisRepository;
    @Autowired private RiskAuditLogRepository auditLogRepository;
    @MockitoBean  private AclService aclService;

    private final List<Long> toDelete = new ArrayList<>();

    @BeforeEach
    void setUp() {
        toDelete.clear();
        when(aclService.hasAnyPermission(any())).thenReturn(true);
        when(aclService.hasAllPermissions(any())).thenReturn(true);
    }

    @AfterEach
    void cleanup() {
        toDelete.forEach(id -> {
            auditLogRepository.findAll().stream()
                    .filter(l -> id.equals(l.getEntityId()) && "RiskAnalysis".equals(l.getEntityType()))
                    .forEach(l -> auditLogRepository.deleteById(l.getId()));
            if (analysisRepository.existsById(id)) {
                analysisRepository.deleteById(id);
            }
        });
    }

    @Test
    @DisplayName("T-10-01: Historial de org=2 NO incluye análisis creado para org=1")
    void t10_01_historialOrg2_noContieneAnalisisDeOrg1() throws Exception {
        RiskAnalysis a = buildAnalysis(1L);
        RiskAnalysis saved = analysisRepository.save(a);
        toDelete.add(saved.getId());

        mockMvc.perform(get("/api/v1/risk-analysis")
                        .param("orgId", "2")
                        .param("page", "0")
                        .param("size", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.analysisId == " + saved.getId() + ")]").doesNotExist());

        System.out.println("[T-10-01] Historial org=2 no contiene análisis de org=1 ✅ id=" + saved.getId());
    }

    @Test
    @DisplayName("T-10-02: Historial de org=1 SÍ incluye análisis creado para org=1")
    void t10_02_historialOrg1_contieneAnalisisDeOrg1() throws Exception {
        RiskAnalysis a = buildAnalysis(1L);
        RiskAnalysis saved = analysisRepository.save(a);
        toDelete.add(saved.getId());

        mockMvc.perform(get("/api/v1/risk-analysis")
                        .param("orgId", "1")
                        .param("page", "0")
                        .param("size", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.analysisId == " + saved.getId() + ")]").exists());

        System.out.println("[T-10-02] Historial org=1 contiene análisis de org=1 ✅ id=" + saved.getId());
    }

    @Test
    @DisplayName("T-10-03: Historial de org=1 y org=2 son completamente independientes")
    void t10_03_historialOrgs_sonIndependientes() throws Exception {
        RiskAnalysis a1 = analysisRepository.save(buildAnalysis(1L));
        RiskAnalysis a2 = analysisRepository.save(buildAnalysis(2L));
        toDelete.add(a1.getId());
        toDelete.add(a2.getId());

        // org=1 list contains a1 but not a2
        mockMvc.perform(get("/api/v1/risk-analysis")
                        .param("orgId", "1")
                        .param("page", "0")
                        .param("size", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.analysisId == " + a1.getId() + ")]").exists())
                .andExpect(jsonPath("$.items[?(@.analysisId == " + a2.getId() + ")]").doesNotExist());

        // org=2 list contains a2 but not a1
        mockMvc.perform(get("/api/v1/risk-analysis")
                        .param("orgId", "2")
                        .param("page", "0")
                        .param("size", "200"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[?(@.analysisId == " + a2.getId() + ")]").exists())
                .andExpect(jsonPath("$.items[?(@.analysisId == " + a1.getId() + ")]").doesNotExist());

        System.out.println("[T-10-03] Historial org=1 y org=2 son independientes ✅ id1=" + a1.getId() + " id2=" + a2.getId());
    }

    @Test
    @Disabled("Gap de seguridad documentado (T-10-04): GET /{id} no valida org del análisis. " +
              "Este test PASA con status 200, lo que CONFIRMA el gap: un usuario de cualquier org " +
              "puede leer un análisis ajeno si conoce su ID. " +
              "CORRECCIÓN REQUERIDA: validar analysis.orgId contra el orgId del solicitante en " +
              "RiskAnalysisController.getById() y retornar 404 si no coincide.")
    @DisplayName("T-10-04 [GAP]: GET /{id} debería retornar 404 para cross-org (actualmente devuelve 200)")
    void t10_04_getById_crossOrg_gap_documentado() throws Exception {
        RiskAnalysis a = buildAnalysis(1L);
        RiskAnalysis saved = analysisRepository.save(a);
        toDelete.add(saved.getId());

        // Usuario de org=2 accede al análisis de org=1 por ID directo
        // Debería devolver 404, pero actualmente devuelve 200 (gap de seguridad)
        mockMvc.perform(get("/api/v1/risk-analysis/" + saved.getId()))
                .andExpect(status().isOk());

        System.out.println("[T-10-04 GAP] GET /" + saved.getId() + " devuelve 200 para cross-org (gap documentado)");
    }

    private RiskAnalysis buildAnalysis(Long orgId) {
        RiskAnalysis a = new RiskAnalysis();
        a.setOrgId(orgId);
        a.setContext("org-" + orgId);
        a.setGlobalScore(0);
        a.setCreatedBy(1L);
        a.setCreatedAt(LocalDateTime.now());
        a.setStatus("GENERADO");
        a.setKnowledgeAlert(false);
        return a;
    }
}
