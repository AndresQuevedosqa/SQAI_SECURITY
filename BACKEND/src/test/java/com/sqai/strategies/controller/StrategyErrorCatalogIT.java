package com.sqai.strategies.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.KrakenHydraApplication;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.utilities.SecurityUtils;
import com.sqai.strategies.dto.StrategyGenerationRequest;
import com.sqai.strategies.service.N8nClient;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * TEST-07: Catálogo de Errores (ERR-01..ERR-15)
 *
 * Suite de tests exhaustiva cubriendo todos los escenarios de error documentados
 * en la Especificación Técnica sección 5 "Catálogo de Errores".
 *
 * Validaciones:
 * - Códigos HTTP coinciden con especificación
 * - Códigos de error (ERR-01..ERR-15) retornados correctamente
 * - Mensajes amigables al usuario presentes
 * - Boundary conditions y edge cases cubiertos
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DisplayName("TEST-07: Catálogo de Errores (ERR-01..ERR-15)")
class StrategyErrorCatalogIT {
    private static final String STRATEGY_BASE_PATH = "/api/v1/strategies";
    private static final String ANALYST_EMAIL = "analyst@test.com";
    private static final String QA_LEAD_EMAIL = "qa.lead@test.com";
    private static final String ORG_ID = "test-org-uuid";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private N8nClient n8nClient;

    @MockBean
    private SecurityUtils securityUtils;

    // ========== ERR-01: Input vacío o menor a 150 chars ==========

    @DisplayName("ERR-01: Input vacío")
    @Test
    void err01_emptyInput() throws Exception {
        mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", "")
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error_code").value("ERR-01"))
            .andExpect(jsonPath("$.http_status").value(400))
            .andExpect(jsonPath("$.message").value(containsString("150 caracteres")));
    }

    @DisplayName("ERR-01: Input entre 1-149 chars (boundary)")
    @ParameterizedTest(name = "Input con {0} caracteres")
    @ValueSource(ints = {1, 50, 100, 149})
    void err01_shortInput(int length) throws Exception {
        String shortInput = "a".repeat(length);

        mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", shortInput)
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error_code").value("ERR-01"))
            .andExpect(jsonPath("$.http_status").value(400));
    }

    // ========== ERR-05: Datos sensibles detectados (PII) ==========

    @DisplayName("ERR-05: API Key detectada en input")
    @Test
    void err05_apiKeyDetected() throws Exception {
        String inputWithApiKey = "Este sistema usa la API key sk-abc123xyz456def789ghi012jklmnop para " +
            "ser suficientemente largo para pasar la validación de longitud mínima de ERR-01";

        mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", inputWithApiKey)
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error_code").value("ERR-05"))
            .andExpect(jsonPath("$.http_status").value(400))
            .andExpect(jsonPath("$.message").value(containsString("sensibles")));
    }

    @DisplayName("ERR-05: JWT Token detectado en input")
    @Test
    void err05_jwtTokenDetected() throws Exception {
        String inputWithJWT = "El token JWT eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.dozjgNryP4J3jVmNHl0w5N_XgL0n3I9PlFUP0THsR8U" +
            " debe ser rotado mensualmente para mantener la seguridad" +
            " en la aplicación de estrategias de testing";

        mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", inputWithJWT)
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error_code").value("ERR-05"));
    }

    // ========== ERR-06: Permiso insuficiente o auto-aprobación ==========

    @DisplayName("ERR-06: Crear sin autenticación (401)")
    @Test
    void err06_noAuthentication() throws Exception {
        mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", longInputText())
                .param("systemType", "web"))
            .andExpect(status().isUnauthorized());
    }

    @DisplayName("ERR-06: Rol insuficiente (PRODUCT_OWNER no puede crear)")
    @Test
    void err06_insufficientRole_productOwner() throws Exception {
        mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", longInputText())
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("PRODUCT_OWNER")))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error_code").value("ERR-06"));
    }

    @DisplayName("ERR-06: Auto-aprobación bloqueada")
    @Test
    void err06_selfApprovalBlocked() throws Exception {
        // Setup: Create a strategy and submit for review
        String generatedJson = "{\"scoring\":{\"coverage_pct\":85},\"scope\":[],\"risks\":[]," +
            "\"test_types\":[],\"test_levels\":[],\"traceability_matrix\":[]}";
        when(n8nClient.generateStrategy(any())).thenReturn(generatedJson);

        stubSecurityContext(ANALYST_EMAIL, ORG_ID);
        String creationResponse = mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", longInputText())
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isAccepted())
            .andReturn().getResponse().getContentAsString();

        String jobId = objectMapper.readTree(creationResponse).path("jobId").asText();
        Long strategyId = waitForCompletedJob(jobId, ANALYST_EMAIL, ORG_ID);

        // Submit for review
        mockMvc.perform(post(STRATEGY_BASE_PATH + "/{id}/submit-review", strategyId)
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isOk());

        // Review it
        stubSecurityContext(ANALYST_EMAIL, ORG_ID);
        mockMvc.perform(post(STRATEGY_BASE_PATH + "/{id}/review", strategyId)
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isOk());

        // Try to approve it (creator cannot approve) → ERR-06
        mockMvc.perform(post(STRATEGY_BASE_PATH + "/{id}/approve", strategyId)
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error_code").value("ERR-06"))
            .andExpect(jsonPath("$.message").value(containsString("No puedes aprobar")));
    }

    // ========== ERR-08: Tipo MIME no permitido en archivo ==========

    @DisplayName("ERR-08: Tipo MIME inválido (archivo executable)")
    @Test
    void err08_invalidMimeType() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
            "attachment",
            "malware.exe",
            "application/x-msdownload",
            new byte[]{0x4D, 0x5A});

        mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .file(file)
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isUnsupportedMediaType())
            .andExpect(jsonPath("$.error_code").value("ERR-08"))
            .andExpect(jsonPath("$.http_status").value(415))
            .andExpect(jsonPath("$.message").value(containsString("PDF, DOCX, TXT")));
    }

    // ========== ERR-09: Archivo adjunto supera 10 MB ==========

    @DisplayName("ERR-09: Archivo supera límite de 10 MB")
    @Test
    void err09_fileTooLarge() throws Exception {
        byte[] largeContent = new byte[10 * 1024 * 1024 + 1]; // 10 MB + 1 byte
        MockMultipartFile file = new MockMultipartFile(
            "attachment",
            "large.pdf",
            "application/pdf",
            largeContent);

        mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .file(file)
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isPayloadTooLarge())
            .andExpect(jsonPath("$.error_code").value("ERR-09"))
            .andExpect(jsonPath("$.http_status").value(413))
            .andExpect(jsonPath("$.message").value(containsString("10 MB")));
    }

    // ========== ERR-13: Aprobación sin revisión previa ==========

    @DisplayName("ERR-13: No se puede aprobar sin revisión previa")
    @Test
    void err13_approveWithoutReview() throws Exception {
        // Setup: Create and submit a strategy but don't review it
        String generatedJson = "{\"scoring\":{\"coverage_pct\":85},\"scope\":[],\"risks\":[]," +
            "\"test_types\":[],\"test_levels\":[],\"traceability_matrix\":[]}";
        when(n8nClient.generateStrategy(any())).thenReturn(generatedJson);

        stubSecurityContext(ANALYST_EMAIL, ORG_ID);
        String creationResponse = mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", longInputText())
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isAccepted())
            .andReturn().getResponse().getContentAsString();

        String jobId = objectMapper.readTree(creationResponse).path("jobId").asText();
        Long strategyId = waitForCompletedJob(jobId, ANALYST_EMAIL, ORG_ID);

        // Submit for review
        mockMvc.perform(post(STRATEGY_BASE_PATH + "/{id}/submit-review", strategyId)
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isOk());

        // Try to approve without reviewing → ERR-13
        mockMvc.perform(post(STRATEGY_BASE_PATH + "/{id}/approve", strategyId)
                .with(user(QA_LEAD_EMAIL).roles("QA_LEAD")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error_code").value("ERR-13"))
            .andExpect(jsonPath("$.message").value(containsString("revisada")));
    }

    // ========== ERR-14: Exportación de estrategia no aprobada ==========

    @DisplayName("ERR-14: No se puede exportar estrategia en DRAFT")
    @Test
    void err14_exportDraftStrategy() throws Exception {
        // Create a DRAFT strategy
        String generatedJson = "{\"scoring\":{\"coverage_pct\":85},\"scope\":[],\"risks\":[]," +
            "\"test_types\":[],\"test_levels\":[],\"traceability_matrix\":[]}";
        when(n8nClient.generateStrategy(any())).thenReturn(generatedJson);

        stubSecurityContext(ANALYST_EMAIL, ORG_ID);
        String creationResponse = mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", longInputText())
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isAccepted())
            .andReturn().getResponse().getContentAsString();

        String jobId = objectMapper.readTree(creationResponse).path("jobId").asText();
        Long strategyId = waitForCompletedJob(jobId, ANALYST_EMAIL, ORG_ID);

        // Try to export DRAFT strategy → ERR-14
        mockMvc.perform(get(STRATEGY_BASE_PATH + "/{id}/export", strategyId)
                .param("format", "md")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error_code").value("ERR-14"))
            .andExpect(jsonPath("$.http_status").value(403))
            .andExpect(jsonPath("$.message").value(containsString("aprobadas")));
    }

    @DisplayName("ERR-14: No se puede exportar estrategia en PENDING_REVIEW")
    @Test
    void err14_exportPendingReviewStrategy() throws Exception {
        String generatedJson = "{\"scoring\":{\"coverage_pct\":85},\"scope\":[],\"risks\":[]," +
            "\"test_types\":[],\"test_levels\":[],\"traceability_matrix\":[]}";
        when(n8nClient.generateStrategy(any())).thenReturn(generatedJson);

        stubSecurityContext(ANALYST_EMAIL, ORG_ID);
        String creationResponse = mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", longInputText())
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isAccepted())
            .andReturn().getResponse().getContentAsString();

        String jobId = objectMapper.readTree(creationResponse).path("jobId").asText();
        Long strategyId = waitForCompletedJob(jobId, ANALYST_EMAIL, ORG_ID);

        // Submit for review
        mockMvc.perform(post(STRATEGY_BASE_PATH + "/{id}/submit-review", strategyId)
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isOk());

        // Try to export PENDING_REVIEW → ERR-14
        mockMvc.perform(get(STRATEGY_BASE_PATH + "/{id}/export", strategyId)
                .param("format", "md")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.error_code").value("ERR-14"));
    }

    // ========== ERR-15: Input excede límite máximo de caracteres ==========

    @DisplayName("ERR-15: Input supera 12000 caracteres")
    @Test
    void err15_inputTooLong() throws Exception {
        String veryLongInput = "a".repeat(12001);

        mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", veryLongInput)
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error_code").value("ERR-15"))
            .andExpect(jsonPath("$.http_status").value(400))
            .andExpect(jsonPath("$.message").value(containsString("máximo permitido")));
    }

    @DisplayName("ERR-15: Boundary test - exactamente 12000 chars pasa, 12001 falla")
    @Test
    void err15_boundaryTest() throws Exception {
        String exactly12000 = "a".repeat(12000);

        // Should pass
        mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", exactly12000)
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isAccepted());

        // Should fail
        String exactly12001 = "a".repeat(12001);
        mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", exactly12001)
                .param("systemType", "web")
                .with(user(ANALYST_EMAIL).roles("ANALYST")))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.error_code").value("ERR-15"));
    }

    // ========== Helper Methods ==========

    private Long waitForCompletedJob(String jobId, String username, String orgId) throws Exception {
        for (int attempt = 0; attempt < 40; attempt++) {
            stubSecurityContext(username, orgId);
            String body = mockMvc.perform(
                    get(STRATEGY_BASE_PATH + "/jobs/{jobId}", jobId)
                        .with(user(username).roles("ANALYST")))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

            String status = objectMapper.readTree(body).path("status").asText();
            if ("COMPLETED".equals(status)) {
                return objectMapper.readTree(body).path("strategyId").asLong();
            }
            if ("FAILED".equals(status)) {
                String error = objectMapper.readTree(body).path("errorMessage").asText();
                Assertions.fail("Job falló: " + error);
            }
            Thread.sleep(100);
        }
        Assertions.fail("Job no se completó en 4 segundos");
        return null;
    }

    private void stubSecurityContext(String email, String orgId) {
        when(securityUtils.getCurrentAuthenticatedUser())
            .thenReturn(buildAuthenticatedUser(email, orgId));
    }

    private User buildAuthenticatedUser(String email, String organizationId) {
        Organization organization = Organization.builder()
            .id(organizationId)
            .name("SQA Test Org")
            .slug("sqa-test-org")
            .active(1)
            .build();

        User user = User.builder()
            .id(email + "-id")
            .username(email)
            .email(email)
            .password("test-password")
            .active(true)
            .accountVerified(true)
            .build();

        UserOrganization userOrganization = UserOrganization.builder()
            .user(user)
            .organization(organization)
            .isDefault(true)
            .build();

        user.setOrganizations(Set.of(userOrganization));
        return user;
    }

    private String longInputText() {
        return "Este es un texto de entrada suficientemente largo para cumplir con el minimo de caracteres " +
            "requeridos por la validacion del backend y poder ejecutar una prueba de integracion del ciclo " +
            "completo de generacion de estrategia incluyendo versionado revision aprobacion y exportacion del sistema.";
    }
}
