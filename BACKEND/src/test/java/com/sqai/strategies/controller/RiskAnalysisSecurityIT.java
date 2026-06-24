package com.sqai.strategies.controller;

import com.kraken.KrakenHydraApplication;
import com.kraken.services.v1.AclService;
import com.kraken.utilities.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T-09: Tests de seguridad del RiskAnalysisController.
 *
 * Verificaciones:
 * - Sin token → 403 (Spring Security rechaza acceso anónimo)
 * - Token malformado → 401 (JwtAuthenticationFilter)
 * - Token válido + sin permiso RISK_ANALYSIS_READ/RISK_ANALYSIS_EXECUTE → 403 (PermissionInterceptor)
 * - Token válido + con permiso → 200 (llega al controlador y consulta MySQL real)
 *
 * Usa filtros de seguridad reales. AclService mockeado para controlar permisos sin BD de usuarios.
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DisplayName("T-09: Seguridad RiskAnalysis — JWT + Permisos FEAT-10")
class RiskAnalysisSecurityIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private AclService aclService;

    private String tokenValido;

    @BeforeEach
    void setUp() {
        tokenValido = jwtUtil.generateToken("analista@sqasa.co", "ANALYST", 1);
        // Default: sin permiso
        when(aclService.hasAnyPermission(any())).thenReturn(false);
        when(aclService.hasAllPermissions(any())).thenReturn(false);
    }

    // ── Sin token ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("T-09-01: GET /risk-analysis sin Authorization → 403 (acceso anónimo bloqueado)")
    void t09_01_listar_sinToken_retorna403() throws Exception {
        mockMvc.perform(get("/api/v1/risk-analysis").param("orgId", "1"))
                .andExpect(status().isForbidden());
        System.out.println("[T-09-01] GET /risk-analysis sin token → 403 ✅");
    }

    @Test
    @DisplayName("T-09-02: GET /risk-analysis/{id} sin Authorization → 403")
    void t09_02_getById_sinToken_retorna403() throws Exception {
        mockMvc.perform(get("/api/v1/risk-analysis/1"))
                .andExpect(status().isForbidden());
        System.out.println("[T-09-02] GET /risk-analysis/1 sin token → 403 ✅");
    }

    // ── Token inválido ───────────────────────────────────────────────────────

    @Test
    @DisplayName("T-09-03: GET /risk-analysis con token malformado → 401 (JwtAuthenticationFilter)")
    void t09_03_listar_tokenMalformado_retorna401() throws Exception {
        mockMvc.perform(get("/api/v1/risk-analysis")
                        .param("orgId", "1")
                        .header("Authorization", "Bearer eyJ.token.invalido"))
                .andExpect(status().isUnauthorized());
        System.out.println("[T-09-03] GET /risk-analysis con token inválido → 401 ✅");
    }

    // ── Token válido, sin permiso ────────────────────────────────────────────

    @Test
    @DisplayName("T-09-04: GET /risk-analysis con token válido pero sin permiso RISK_ANALYSIS_READ → 403")
    void t09_04_listar_tokenValido_sinPermiso_retorna403() throws Exception {
        mockMvc.perform(get("/api/v1/risk-analysis")
                        .param("orgId", "1")
                        .header("Authorization", "Bearer " + tokenValido))
                .andExpect(status().isForbidden());
        System.out.println("[T-09-04] GET /risk-analysis sin permiso RISK_ANALYSIS_READ → 403 ✅");
    }

    @Test
    @DisplayName("T-09-05: POST /risk-analysis con token válido pero sin permiso RISK_ANALYSIS_EXECUTE → 403")
    void t09_05_submit_tokenValido_sinPermiso_retorna403() throws Exception {
        mockMvc.perform(multipart("/api/v1/risk-analysis")
                        .param("orgId", "1")
                        .param("createdBy", "1")
                        .header("Authorization", "Bearer " + tokenValido))
                .andExpect(status().isForbidden());
        System.out.println("[T-09-05] POST /risk-analysis sin permiso RISK_ANALYSIS_EXECUTE → 403 ✅");
    }

    @Test
    @DisplayName("T-09-06: GET /risk-analysis/{id} con token válido pero sin permiso RISK_ANALYSIS_READ → 403")
    void t09_06_getById_tokenValido_sinPermiso_retorna403() throws Exception {
        mockMvc.perform(get("/api/v1/risk-analysis/1")
                        .header("Authorization", "Bearer " + tokenValido))
                .andExpect(status().isForbidden());
        System.out.println("[T-09-06] GET /risk-analysis/1 sin permiso → 403 ✅");
    }

    // ── Token válido, con permiso ────────────────────────────────────────────

    @Test
    @DisplayName("T-09-07: GET /risk-analysis con token válido y permiso RISK_ANALYSIS_READ → 200")
    void t09_07_listar_tokenValido_conPermiso_retorna200() throws Exception {
        when(aclService.hasAnyPermission(any())).thenReturn(true);

        mockMvc.perform(get("/api/v1/risk-analysis")
                        .param("orgId", "1")
                        .param("page", "0")
                        .param("size", "10")
                        .header("Authorization", "Bearer " + tokenValido))
                .andExpect(status().isOk());
        System.out.println("[T-09-07] GET /risk-analysis con permiso → 200 ✅");
    }
}
