package com.sqai.krakenassistant.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.KrakenHydraApplication;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.services.v1.AclService;
import com.kraken.utilities.SecurityUtils;
import com.sqai.krakenassistant.entity.JobStatus;
import com.sqai.krakenassistant.entity.KrakenAssistantJob;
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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * TE-02, TE-04, TE-09 — Seguridad y aislamiento de organizaciones.
 *
 * TE-02: Sin permiso KRAKEN_ASSISTANT_USE → 403
 * TE-04: test_case_id de otra organización → 404
 * TE-09: GET job de otra org → 404 + audit cause=cross_org_attempt
 *
 * TE-02 requiere filtros activos; TE-04/09 usan addFilters=false con SecurityUtils mockeado.
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc(addFilters = false)
class KrakenAssistantSecurityIT {

    private static final String JOBS = "/api/v1/automations/ai-assistant/jobs";

    @Autowired MockMvc mockMvc;
    @Autowired ObjectMapper objectMapper;
    @Autowired KrakenAssistantJobRepository jobRepo;
    @Autowired KrakenAssistantAuditRepository auditRepo;
    @Autowired JdbcTemplate jdbc;
    @MockitoBean AclService aclService;
    @MockitoBean SecurityUtils securityUtils;

    private String realUserId;
    private String realOrgId;
    private String otherUserId;
    private String otherOrgId;
    private final List<String> jobsToDelete = new ArrayList<>();
    private final List<String> auditsToDelete = new ArrayList<>();

    @BeforeEach
    void setUp() {
        // Obtiene dos pares usuario/org distintos del DB para probar aislamiento cross-org
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT u.id AS user_id, uo.organization_id " +
                "FROM users u JOIN user_organizations uo ON uo.user_id = u.id " +
                "WHERE uo.deleted_at IS NULL LIMIT 2");

        realUserId = (String) rows.get(0).get("user_id");
        realOrgId  = (String) rows.get(0).get("organization_id");

        if (rows.size() > 1) {
            otherUserId = (String) rows.get(1).get("user_id");
            otherOrgId  = (String) rows.get(1).get("organization_id");
        } else {
            // fallback: misma org distinto UUID para simular "org desconocida"
            otherUserId = realUserId;
            otherOrgId  = "00000000-ffff-ffff-ffff-000000000000";
        }

        when(aclService.hasAnyPermission(any())).thenReturn(true);
        when(aclService.hasAllPermissions(any())).thenReturn(true);
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(buildUser(realUserId, realOrgId));
    }

    @AfterEach
    void cleanup() {
        auditsToDelete.forEach(id -> { try { auditRepo.deleteById(id); } catch (Exception ignored) {} });
        jobsToDelete.forEach(id -> jobRepo.findById(id).ifPresent(job -> {
            if (job.getAuditId() != null) {
                try { auditRepo.deleteById(job.getAuditId()); } catch (Exception ignored) {}
            }
            try { jobRepo.deleteById(id); } catch (Exception ignored) {}
        }));
        // limpia audits cross_org_attempt generados durante las pruebas
        auditRepo.findAll().stream()
                .filter(a -> "cross_org_attempt".equals(a.getCause())
                        && (realUserId.equals(a.getUserId()) || otherUserId.equals(a.getUserId())))
                .forEach(a -> { try { auditRepo.deleteById(a.getAuditId()); } catch (Exception ignored) {} });
        auditsToDelete.clear();
        jobsToDelete.clear();
    }

    // ── TE-02: Sin permiso → 403 ─────────────────────────────────────────────
    // Nota: con addFilters=false la capa de seguridad está deshabilitada.
    // Este test verifica el comportamiento del AclService cuando devuelve false.

    @Test
    void te02_sinPermiso_devuelve403() throws Exception {
        when(aclService.hasAnyPermission(any())).thenReturn(false);
        when(aclService.hasAllPermissions(any())).thenReturn(false);

        String body = """
                { "input_text": "Escenario sin permiso KRAKEN_ASSISTANT_USE test FEAT14",
                  "input_type": "GHERKIN", "source": "KRAKEN_CHAT" }
                """;

        mockMvc.perform(post(JOBS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        System.out.println("[TE-02] Sin permiso → 403 ✓");
    }

    // ── TE-04: test_case_id de otra org → 404 ────────────────────────────────

    @Test
    void te04_testCaseDeOtraOrg_devuelve404() throws Exception {
        // Busca un test_case que pertenezca a una org distinta a realOrgId
        // Si no hay ninguno, usa un UUID aleatorio (no existe → mismo efecto 404)
        String foreignCasePublicId = jdbc.queryForList(
                "SELECT tc.public_id FROM test_case tc " +
                "JOIN users u ON u.id = tc.created_by " +
                "JOIN user_organizations uo ON uo.user_id = u.id " +
                "WHERE uo.organization_id != ? AND tc.deleted_at IS NULL AND tc.public_id IS NOT NULL LIMIT 1",
                realOrgId)
                .stream()
                .findFirst()
                .map(r -> (String) r.get("public_id"))
                .orElse(UUID.randomUUID().toString());

        String body = String.format("""
                { "input_text": "Verificar que el caso de prueba existe y es correcto en el sistema",
                  "input_type": "GHERKIN", "source": "KRAKEN_CHAT",
                  "test_case_id": "%s" }
                """, foreignCasePublicId);

        mockMvc.perform(post(JOBS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("KRAKEN_AI_010_TEST_CASE_NOT_FOUND"));

        System.out.println("[TE-04] test_case_id de otra org → 404 KRAKEN_AI_010 ✓");
    }

    // ── TE-09: GET job de otra org → 404 + audit cross_org_attempt ──────────

    @Test
    void te09_getJobDeOtraOrg_devuelve404YAuditCrossOrg() throws Exception {
        // Crea un job asociado a realOrgId directamente en DB
        KrakenAssistantJob job = buildJobForOrg(realUserId, realOrgId);
        jobRepo.save(job);
        jobsToDelete.add(job.getJobId());

        // Ahora el atacante tiene otherUserId/otherOrgId e intenta ver el job de realOrgId
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(buildUser(otherUserId, otherOrgId));

        MvcResult result = mockMvc.perform(get(JOBS + "/" + job.getJobId()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("KRAKEN_AI_013_JOB_NOT_FOUND"))
                .andReturn();

        // Verifica que se creó un audit con cause=cross_org_attempt
        boolean auditCreated = auditRepo.findAll().stream()
                .anyMatch(a -> "cross_org_attempt".equals(a.getCause())
                        && otherUserId.equals(a.getUserId()));
        assertThat(auditCreated)
                .as("Debe existir un audit con cause=cross_org_attempt para el usuario atacante")
                .isTrue();

        System.out.println("[TE-09] GET job de otra org → 404 + audit cross_org_attempt ✓");
    }

    // ── helpers ──────────────────────────────────────────────────────────────

    private KrakenAssistantJob buildJobForOrg(String userId, String orgId) {
        KrakenAssistantJob job = new KrakenAssistantJob();
        job.setJobId(UUID.randomUUID().toString());
        job.setUserId(userId);
        job.setOrganizationId(orgId);
        job.setInputType(com.sqai.krakenassistant.dto.InputType.GHERKIN);
        job.setInputTextMasked("Escenario de prueba para aislamiento de org FEAT14");
        job.setMaskingApplied(false);
        job.setSource(com.sqai.krakenassistant.dto.JobSource.KRAKEN_CHAT);
        job.setStatus(JobStatus.COMPLETED);
        return job;
    }

    private User buildUser(String userId, String orgId) {
        Organization org = Organization.builder()
                .id(orgId).name("Security Test Org").slug("sec-test-org").active(1).build();
        User user = User.builder()
                .id(userId).username("sec-test@sqasa.co").email("sec-test@sqasa.co")
                .password("test-pwd").active(true).accountVerified(true).build();
        UserOrganization uo = UserOrganization.builder()
                .user(user).organization(org).isDefault(true).build();
        user.setOrganizations(Set.of(uo));
        return user;
    }
}
