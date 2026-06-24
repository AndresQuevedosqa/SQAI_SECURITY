package com.sqai.krakenassistant.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.KrakenHydraApplication;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.services.v1.AclService;
import com.kraken.utilities.SecurityUtils;
import com.sqai.krakenassistant.adapter.MockAiBackendAdapter;
import com.sqai.krakenassistant.repository.KrakenAssistantAuditRepository;
import com.sqai.krakenassistant.repository.KrakenAssistantJobRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * TE-01, TE-05, TE-06, TE-07, TE-14 — Integración KrakenAssistantController.
 * MySQL real (db_testing_kh) + MockLLM activado via application-test.properties.
 * Patrón: @AutoConfigureMockMvc(addFilters=false) + @MockitoBean AclService + SecurityUtils.
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc(addFilters = false)
class KrakenAssistantControllerIT {

    private static final String BASE = "/api/v1/automations/ai-assistant";
    private static final String JOBS = BASE + "/jobs";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired KrakenAssistantJobRepository jobRepo;
    @Autowired KrakenAssistantAuditRepository auditRepo;
    @Autowired JdbcTemplate jdbc;
    @Autowired(required = false) MockAiBackendAdapter mockAdapter;
    @MockitoBean AclService aclService;
    @MockitoBean SecurityUtils securityUtils;

    private String realUserId;
    private String realOrgId;
    private final List<String> jobsToDelete = new ArrayList<>();

    @BeforeEach
    void setUp() {
        Map<String, Object> row = jdbc.queryForMap(
                "SELECT u.id AS user_id, uo.organization_id " +
                "FROM users u JOIN user_organizations uo ON uo.user_id = u.id " +
                "WHERE uo.deleted_at IS NULL LIMIT 1");
        realUserId = (String) row.get("user_id");
        realOrgId  = (String) row.get("organization_id");

        when(aclService.hasAnyPermission(any())).thenReturn(true);
        when(aclService.hasAllPermissions(any())).thenReturn(true);
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(buildUser(realUserId, realOrgId));

        if (mockAdapter != null) mockAdapter.setMockBehavior("SUCCESS");
    }

    @AfterEach
    void cleanup() {
        jobsToDelete.forEach(id -> jobRepo.findById(id).ifPresent(job -> {
            if (job.getAuditId() != null) {
                try { auditRepo.deleteById(job.getAuditId()); } catch (Exception ignored) {}
            }
            try { jobRepo.deleteById(id); } catch (Exception ignored) {}
        }));
        // limpia audits huérfanos del usuario de test (masking, cross-org)
        auditRepo.findAll().stream()
                .filter(a -> realUserId != null && realUserId.equals(a.getUserId()))
                .forEach(a -> { try { auditRepo.deleteById(a.getAuditId()); } catch (Exception ignored) {} });
        jobsToDelete.clear();
    }

    // ── TE-01: Flujo feliz POST → poll → COMPLETED ───────────────────────────

    @Test
    void te01_flujoCOMPLETED_postPollCompleted() throws Exception {
        String body = """
                { "input_text": "Dado que el usuario está en la página de login cuando ingresa sus credenciales válidas entonces el sistema lo redirige al dashboard",
                  "input_type": "GHERKIN", "source": "KRAKEN_CHAT" }
                """;

        MvcResult post = mockMvc.perform(post(JOBS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isAccepted())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.job_id").isNotEmpty())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.polling_url").isNotEmpty())
                .andReturn();

        String jobId = objectMapper.readTree(post.getResponse().getContentAsString())
                .path("job_id").asText();
        jobsToDelete.add(jobId);

        JsonNode result = pollUntilTerminal(jobId, 30, 300);
        assertThat(result.path("status").asText()).isEqualTo("COMPLETED");
        assertThat(result.path("steps").isArray()).isTrue();
        assertThat(result.path("steps").size()).isGreaterThan(0);
        assertThat(result.path("mapped_count").asInt()).isGreaterThanOrEqualTo(0);

        System.out.println("[TE-01] job=" + jobId + " COMPLETED con " +
                result.path("steps").size() + " pasos");
    }

    // ── TE-05: LLM timeout → job FAILED KRAKEN_AI_007 ───────────────────────

    @Test
    void te05_timeout_jobFallado_KRAKEN_AI_007() throws Exception {
        if (mockAdapter != null) mockAdapter.setMockBehavior("TIMEOUT");

        String body = """
                { "input_text": "Escenario de prueba para timeout del asistente IA Kraken FEAT14",
                  "input_type": "NARRATIVE", "source": "KRAKEN_CHAT" }
                """;

        MvcResult post = mockMvc.perform(post(JOBS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isAccepted())
                .andReturn();

        String jobId = objectMapper.readTree(post.getResponse().getContentAsString())
                .path("job_id").asText();
        jobsToDelete.add(jobId);

        JsonNode result = pollUntilTerminal(jobId, 30, 300);
        assertThat(result.path("status").asText()).isEqualTo("FAILED");
        assertThat(result.path("error").path("code").asText())
                .isEqualTo("KRAKEN_AI_007_AI_TIMEOUT");

        System.out.println("[TE-05] job=" + jobId + " FAILED KRAKEN_AI_007 ✓");
    }

    // ── TE-06: LLM vacío → job FAILED KRAKEN_AI_004 ─────────────────────────

    @Test
    void te06a_empty_jobFallado_KRAKEN_AI_004() throws Exception {
        if (mockAdapter != null) mockAdapter.setMockBehavior("EMPTY");

        MvcResult post = postJob("Escenario para respuesta vacía del LLM Kraken test FEAT14");
        String jobId = extractJobId(post);
        jobsToDelete.add(jobId);

        JsonNode result = pollUntilTerminal(jobId, 30, 300);
        assertThat(result.path("status").asText()).isEqualTo("FAILED");
        assertThat(result.path("error").path("code").asText())
                .isEqualTo("KRAKEN_AI_004_AI_INVALID_RESPONSE");

        System.out.println("[TE-06a] EMPTY → FAILED KRAKEN_AI_004 ✓");
    }

    @Test
    void te06b_malformed_jobFallado_KRAKEN_AI_004() throws Exception {
        if (mockAdapter != null) mockAdapter.setMockBehavior("MALFORMED");

        MvcResult post = postJob("Escenario para respuesta malformada del LLM Kraken test FEAT14");
        String jobId = extractJobId(post);
        jobsToDelete.add(jobId);

        JsonNode result = pollUntilTerminal(jobId, 30, 300);
        assertThat(result.path("status").asText()).isEqualTo("FAILED");
        assertThat(result.path("error").path("code").asText())
                .isEqualTo("KRAKEN_AI_004_AI_INVALID_RESPONSE");

        System.out.println("[TE-06b] MALFORMED → FAILED KRAKEN_AI_004 ✓");
    }

    @Test
    void te06c_nonSpanish_jobFallado_KRAKEN_AI_004() throws Exception {
        if (mockAdapter != null) mockAdapter.setMockBehavior("NON_SPANISH");

        MvcResult post = postJob("Escenario para respuesta en idioma incorrecto del LLM Kraken FEAT14");
        String jobId = extractJobId(post);
        jobsToDelete.add(jobId);

        JsonNode result = pollUntilTerminal(jobId, 30, 300);
        assertThat(result.path("status").asText()).isEqualTo("FAILED");
        assertThat(result.path("error").path("code").asText())
                .isEqualTo("KRAKEN_AI_004_AI_INVALID_RESPONSE");

        System.out.println("[TE-06c] NON_SPANISH → FAILED KRAKEN_AI_004 ✓");
    }

    // ── TE-07: Cero match en catálogo → job FAILED KRAKEN_AI_009 ────────────

    @Test
    void te07_ceroMatch_jobFallado_KRAKEN_AI_009() throws Exception {
        if (mockAdapter != null) mockAdapter.setMockBehavior("NO_MATCH");

        MvcResult post = postJob("Escenario sin coincidencia en el catálogo de acciones Kraken test FEAT14");
        String jobId = extractJobId(post);
        jobsToDelete.add(jobId);

        JsonNode result = pollUntilTerminal(jobId, 30, 300);
        assertThat(result.path("status").asText()).isEqualTo("FAILED");
        assertThat(result.path("error").path("code").asText())
                .isEqualTo("KRAKEN_AI_009_NO_CATALOG_MATCH");

        System.out.println("[TE-07] NO_MATCH → FAILED KRAKEN_AI_009 ✓");
    }

    // ── TE-14: Errores 5xx no exponen stack traces ni paquetes Java ──────────

    @Test
    void te14_inputInvalido_errorNoExponeInternos() throws Exception {
        // Input vacío → 400 — el body de error no debe contener rutas de paquetes Java
        MvcResult result = mockMvc.perform(post(JOBS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"input_text\": \"\", \"input_type\": \"GHERKIN\", \"source\": \"KRAKEN_CHAT\" }"))
                .andExpect(status().isBadRequest())
                .andReturn();

        String respBody = result.getResponse().getContentAsString();
        assertThat(respBody).doesNotContain("com.sqai", "com.kraken", "java.lang",
                "StackTrace", "stackTrace", "at org.", "NullPointerException",
                "SQLException", "HibernateException");
        assertThat(respBody).contains("code");

        System.out.println("[TE-14] Error 400 no expone internos: " + respBody);
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private MvcResult postJob(String inputText) throws Exception {
        String body = String.format(
                "{ \"input_text\": \"%s\", \"input_type\": \"NARRATIVE\", \"source\": \"KRAKEN_CHAT\" }",
                inputText);
        return mockMvc.perform(post(JOBS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isAccepted())
                .andReturn();
    }

    private String extractJobId(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("job_id").asText();
    }

    private JsonNode pollUntilTerminal(String jobId, int maxAttempts, long sleepMs)
            throws Exception {
        for (int i = 0; i < maxAttempts; i++) {
            MvcResult poll = mockMvc.perform(get(JOBS + "/" + jobId)).andReturn();
            JsonNode body = objectMapper.readTree(poll.getResponse().getContentAsString());
            String status = body.path("status").asText();
            if ("COMPLETED".equals(status) || "FAILED".equals(status)) return body;
            Thread.sleep(sleepMs);
        }
        throw new AssertionError("Job " + jobId + " no terminó en " + maxAttempts + " intentos");
    }

    private User buildUser(String userId, String orgId) {
        Organization org = Organization.builder()
                .id(orgId).name("Test Org FEAT14").slug("test-org-feat14").active(1).build();
        User user = User.builder()
                .id(userId).username("test-feat14@sqasa.co").email("test-feat14@sqasa.co")
                .password("test-pwd").active(true).accountVerified(true).build();
        UserOrganization uo = UserOrganization.builder()
                .user(user).organization(org).isDefault(true).build();
        user.setOrganizations(Set.of(uo));
        return user;
    }
}
