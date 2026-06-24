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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * T-08: Tests de seguridad del KnowledgeBaseController.
 *
 * Verificaciones:
 * - Sin token → 403 (Spring Security rechaza acceso anónimo en perfil stateless)
 * - Token malformado → 401 (JwtAuthenticationFilter rechaza y responde 401 explícitamente)
 * - Token válido + sin permiso KNOWLEDGE_RULES_READ/CREATE → 403 (PermissionInterceptor)
 * - Token válido + con permiso → 200 (pasa filtros y llega al controlador)
 *
 * Usa filtros de seguridad reales (addFilters no deshabilitado).
 * AclService mockeado para controlar el resultado del chequeo de permiso sin depender de BD de usuarios.
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DisplayName("T-08: Seguridad KnowledgeBase — JWT + Permisos FEAT-10")
class KnowledgeBaseSecurityIT {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtUtil jwtUtil;

    @MockitoBean
    private AclService aclService;

    private String tokenValido;

    @BeforeEach
    void setUp() {
        // skipTokenVersionValidation=true en perfil test — JwtAuthenticationFilter no consulta BD para versión
        tokenValido = jwtUtil.generateToken("analista@sqasa.co", "ANALYST", 1);
        // Default: sin permiso (todos los tests de seguridad negativa)
        when(aclService.hasAnyPermission(any())).thenReturn(false);
        when(aclService.hasAllPermissions(any())).thenReturn(false);
    }

    // ── Sin token ────────────────────────────────────────────────────────────

    @Test
    @DisplayName("T-08-01: GET /rules sin Authorization → 403 (acceso anónimo bloqueado)")
    void t08_01_listar_sinToken_retorna403() throws Exception {
        mockMvc.perform(get("/api/v1/knowledge-base/rules").param("orgId", "1"))
                .andExpect(status().isForbidden());
        System.out.println("[T-08-01] GET /knowledge-base/rules sin token → 403 ✅");
    }

    // ── Token inválido ───────────────────────────────────────────────────────

    @Test
    @DisplayName("T-08-02: GET /rules con token malformado → 401 (JwtAuthenticationFilter)")
    void t08_02_listar_tokenMalformado_retorna401() throws Exception {
        mockMvc.perform(get("/api/v1/knowledge-base/rules")
                        .param("orgId", "1")
                        .header("Authorization", "Bearer eyJ.token.invalido"))
                .andExpect(status().isUnauthorized());
        System.out.println("[T-08-02] GET /knowledge-base/rules con token inválido → 401 ✅");
    }

    // ── Token válido, sin permiso ────────────────────────────────────────────

    @Test
    @DisplayName("T-08-03: GET /rules con token válido pero sin permiso KNOWLEDGE_RULES_READ → 403")
    void t08_03_listar_tokenValido_sinPermiso_retorna403() throws Exception {
        mockMvc.perform(get("/api/v1/knowledge-base/rules")
                        .param("orgId", "1")
                        .header("Authorization", "Bearer " + tokenValido))
                .andExpect(status().isForbidden());
        System.out.println("[T-08-03] GET /knowledge-base/rules sin permiso → 403 ✅");
    }

    @Test
    @DisplayName("T-08-04: POST /rules con token válido pero sin permiso KNOWLEDGE_RULES_CREATE → 403")
    void t08_04_crear_tokenValido_sinPermiso_retorna403() throws Exception {
        String body = """
                {
                  "orgId": 1,
                  "title": "Regla T-08 seguridad",
                  "content": "Contenido de prueba para validar seguridad en creación de regla de conocimiento FEAT-10",
                  "createdBy": 1
                }
                """;

        mockMvc.perform(post("/api/v1/knowledge-base/rules")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .header("Authorization", "Bearer " + tokenValido))
                .andExpect(status().isForbidden());
        System.out.println("[T-08-04] POST /knowledge-base/rules sin permiso → 403 ✅");
    }

    @Test
    @DisplayName("T-08-05: DELETE /rules/{id} con token válido pero sin permiso KNOWLEDGE_RULES_DELETE → 403")
    void t08_05_eliminar_tokenValido_sinPermiso_retorna403() throws Exception {
        mockMvc.perform(delete("/api/v1/knowledge-base/rules/999999")
                        .header("Authorization", "Bearer " + tokenValido))
                .andExpect(status().isForbidden());
        System.out.println("[T-08-05] DELETE /knowledge-base/rules/999999 sin permiso → 403 ✅");
    }

    // ── Token válido, con permiso ────────────────────────────────────────────

    @Test
    @DisplayName("T-08-06: GET /rules con token válido y permiso KNOWLEDGE_RULES_READ → 200")
    void t08_06_listar_tokenValido_conPermiso_retorna200() throws Exception {
        when(aclService.hasAnyPermission(any())).thenReturn(true);

        mockMvc.perform(get("/api/v1/knowledge-base/rules")
                        .param("orgId", "1")
                        .param("status", "ACTIVE")
                        .header("Authorization", "Bearer " + tokenValido))
                .andExpect(status().isOk());
        System.out.println("[T-08-06] GET /knowledge-base/rules con permiso → 200 ✅");
    }
}
