package com.kraken.integration.v1;

import com.kraken.dto.requests.v1.ExportTestCasesRequestDTO;
import com.kraken.enums.Permission;
import com.kraken.models.IntegrationConnection;
import com.kraken.models.Organization;
import com.kraken.models.Role;
import com.kraken.models.TestCase;
import com.kraken.models.TestCaseExport;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.repositories.TestCaseExportRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExportApiContractIntegrationTest extends AbstractFeature06IntegrationTest {

    @Autowired
    private TestCaseExportRepository testCaseExportRepository;

    @Test
    void ct01_postExport_withoutJwt_returnsForbiddenInCurrentSecurityConfig() throws Exception {
        mockMvc.perform(post("/api/v1/test-cases/export")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isForbidden());
    }

    @Test
    void ct02_postExport_withoutExternalIntegrationsPermission_returnsForbidden() throws Exception {
        TestActor actor = createActor(Permission.TEST_CASE_GENERATOR_PROCESS);
        ExportTestCasesRequestDTO request = minimalExportRequest("00000000-0000-0000-0000-000000000000", List.of("1"));
        mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), request))
            .andExpect(status().isForbidden());
    }

    @Test
    void ct03_postExport_withoutTestCaseGeneratorPermission_returnsForbidden() throws Exception {
        TestActor actor = createActor(Permission.EXTERNAL_INTEGRATIONS_INDEX);
        ExportTestCasesRequestDTO request = minimalExportRequest("00000000-0000-0000-0000-000000000000", List.of("1"));
        mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), request))
            .andExpect(status().isForbidden());
    }

    @Test
    void ct04_postExport_with101Cases_returnsValidationError() throws Exception {
        TestActor actor = createActor(Permission.EXTERNAL_INTEGRATIONS_INDEX, Permission.TEST_CASE_GENERATOR_PROCESS);
        List<String> ids = new ArrayList<>();
        for (int id = 1; id <= 101; id++) {
            ids.add(String.valueOf(id));
        }
        ExportTestCasesRequestDTO request = minimalExportRequest("00000000-0000-0000-0000-000000000000", ids);

        // Current global handler maps IllegalOperationException to 400.
        mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), request))
            .andExpect(status().isBadRequest());
    }

    @Test
    void ct05_postCreateConnection_withoutModulePermission_returnsForbidden() throws Exception {
        TestActor actor = createActor();

        mockMvc.perform(authenticatedPost("/api/v1/integrations/connections", actor.token(), Map.of(
                "provider", "jira",
                "base_url", providerBaseUrl(),
                "project", "SQAi Project",
                "project_key", "SQAI",
                "environment", "qa",
                "email", "jira@example.com",
                "credential_type", "api_token",
                "secret", "no-access"
            )))
            .andExpect(status().isForbidden());
    }

    @Test
    void ct06_getExportAudit_withoutQualityReportsPermission_returnsForbidden() throws Exception {
        TestActor actor = createActor(Permission.EXTERNAL_INTEGRATIONS_INDEX);

        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/v1/test-cases/export/audit")
                .header("Authorization", "Bearer " + actor.token()))
            .andExpect(status().isForbidden());
    }

    @Test
    void ct07_ct08_postExport_responseContainsContractFields_andNoSensitiveFields() throws Exception {
        TestActor actor = createActor(Permission.EXTERNAL_INTEGRATIONS_INDEX, Permission.TEST_CASE_GENERATOR_PROCESS);
        IntegrationConnection connection = createJiraConnection(actor, "qa", "jira-secret-ct08");
        var libraryApplication = createLibraryApplication(actor);
        TestCase testCase = createReadyExportableCase(actor, libraryApplication, "CT07");

        WIRE_MOCK.stubFor(get(urlPathEqualTo("/rest/agile/1.0/board"))
            .willReturn(aResponse().withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":1}]}")));
        WIRE_MOCK.stubFor(get(urlPathEqualTo("/rest/agile/1.0/board/1/sprint"))
            .willReturn(aResponse().withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":501,\"name\":\"Sprint 42\",\"state\":\"active\"}]}")));
        WIRE_MOCK.stubFor(com.github.tomakehurst.wiremock.client.WireMock.post(urlPathEqualTo("/rest/api/3/issue"))
            .willReturn(aResponse().withStatus(201)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"key\":\"SQAI-321\",\"self\":\"https://jira.example.com/rest/api/3/issue/321\"}")));

        ExportTestCasesRequestDTO request = minimalExportRequest(connection.getId(), List.of(String.valueOf(testCase.getTestAutomationId())));

        String responseBody = mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), request))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.execution_batch_id").isString())
            .andExpect(jsonPath("$.results").isArray())
            .andExpect(jsonPath("$.operation_status").isString())
            .andReturn()
            .getResponse()
            .getContentAsString();

        assertThat(responseBody)
            .doesNotContain("encrypted_secret")
            .doesNotContain("secret")
            .doesNotContain("api_token")
            .doesNotContain("pat")
            .doesNotContain("active_key")
            .doesNotContain("\"iv\"");
    }

    @Test
    void ct09_putExportAuditById_returnsNotFoundResourceErrorInCurrentControllerSet() throws Exception {
        TestActor actor = createActor(Permission.QUALITY_REPORTS_INDEX);

        mockMvc.perform(put("/api/v1/test-cases/export/audit/some-id")
            .header("Authorization", "Bearer " + actor.token())
            .contentType(MediaType.APPLICATION_JSON)
            .content("{}"))
            .andExpect(status().isNotFound());
    }

    @Test
    void ct10_deleteExportAuditById_returnsNotFoundResourceErrorInCurrentControllerSet() throws Exception {
        TestActor actor = createActor(Permission.QUALITY_REPORTS_INDEX);

        mockMvc.perform(delete("/api/v1/test-cases/export/audit/some-id")
            .header("Authorization", "Bearer " + actor.token()))
            .andExpect(status().isNotFound());
    }

    @Test
    void ct11_unlockWithoutReason_returnsBadRequest() throws Exception {
        TestActor actor = createActor();
        TestActor admin = createActorInOrganization(actor.organization(), Set.of(), "ADMIN");

        mockMvc.perform(authenticatedPost(
                "/api/v1/test-cases/999/unlock",
                admin.token(),
                Map.of("unlock_reason", "")))
            .andExpect(status().isBadRequest());
    }

    @Test
    void ct12_historyForAnalyst_containsOnlyOwnExports() throws Exception {
        TestActor analyst = createActor(Permission.EXTERNAL_INTEGRATIONS_INDEX);
        TestActor qaLead = createActorInOrganization(
            analyst.organization(),
            Set.of(Permission.EXTERNAL_INTEGRATIONS_INDEX),
            "ROLE_QA_LEAD"
        );

        IntegrationConnection connection = createJiraConnection(analyst, "qa", "history-secret");
        var libraryApplication = createLibraryApplication(analyst);
        TestCase case1 = createReadyExportableCase(analyst, libraryApplication, "ct12-1");
        TestCase case2 = createReadyExportableCase(analyst, libraryApplication, "ct12-2");

        saveExport(case1, connection, analyst.user().getId(), analyst.organization().getId(), "batch-ct12-a");
        saveExport(case2, connection, qaLead.user().getId(), analyst.organization().getId(), "batch-ct12-b");

        String body = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/v1/test-cases/export/history")
                .header("Authorization", "Bearer " + analyst.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(1))
            .andReturn()
            .getResponse()
            .getContentAsString();

        assertThat(body).contains("batch-ct12-a");
        assertThat(body).doesNotContain("batch-ct12-b");
    }

    @Test
    void ct13_historyForQaLeadWithQualityReports_containsOrganizationExports() throws Exception {
        TestActor analyst = createActor(Permission.EXTERNAL_INTEGRATIONS_INDEX);
        TestActor qaLead = createActorInOrganization(
            analyst.organization(),
            Set.of(Permission.EXTERNAL_INTEGRATIONS_INDEX, Permission.QUALITY_REPORTS_INDEX),
            "ROLE_QA_LEAD"
        );

        IntegrationConnection connection = createJiraConnection(analyst, "qa", "history-secret-2");
        var libraryApplication = createLibraryApplication(analyst);
        TestCase case1 = createReadyExportableCase(analyst, libraryApplication, "ct13-1");
        TestCase case2 = createReadyExportableCase(analyst, libraryApplication, "ct13-2");

        saveExport(case1, connection, analyst.user().getId(), analyst.organization().getId(), "batch-ct13-a");
        saveExport(case2, connection, qaLead.user().getId(), analyst.organization().getId(), "batch-ct13-b");

        String body = mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                .get("/api/v1/test-cases/export/history")
                .header("Authorization", "Bearer " + qaLead.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content.length()").value(2))
            .andReturn()
            .getResponse()
            .getContentAsString();

        assertThat(body).contains("batch-ct13-a");
        assertThat(body).contains("batch-ct13-b");
    }

    private ExportTestCasesRequestDTO minimalExportRequest(String connectionId, List<String> testCaseIds) {
        ExportTestCasesRequestDTO request = new ExportTestCasesRequestDTO();
        request.setConnectionId(connectionId);
        request.setSprintOrFolder("Sprint 42");
        request.setCases(testCaseIds.stream()
            .map(id -> new ExportTestCasesRequestDTO.ExportCasePayloadDTO(id, "Case " + id, "Case " + id))
            .toList());
        return request;
    }

    private TestActor createActorInOrganization(Organization organization,
                                                Set<Permission> permissions,
                                                String roleName) {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        Set<com.kraken.models.Permission> permissionEntities = new HashSet<>();
        for (Permission permission : permissions) {
            permissionEntities.add(permissionRepository.findByCode(permission.name())
                .orElseGet(() -> permissionRepository.save(com.kraken.models.Permission.builder()
                    .code(permission.name())
                    .name(permission.name())
                    .description("Created by integration test")
                    .build())));
        }

        Role role = roleRepository.findByName(roleName)
            .orElseGet(() -> roleRepository.save(Role.builder()
                .name(roleName)
                .description("Contract test role")
                .permissions(new HashSet<>())
                .build()));

        role.setPermissions(permissionEntities);
        role = roleRepository.save(role);

        User user = userRepository.save(User.builder()
            .username("feat06_contract_" + suffix)
            .email("feat06_contract_" + suffix + "@example.com")
            .password("test-password")
            .tokenVersion(0)
            .accountVerified(true)
            .active(true)
            .roles(new HashSet<>(Set.of(role)))
            .build());

        userOrganizationRepository.save(UserOrganization.builder()
            .user(user)
            .organization(organization)
            .isDefault(true)
            .build());

        String token = jwtUtil.generateToken(user.getEmail(), role.getName(), user.getTokenVersion());
        return new TestActor(token, user, organization);
    }

    private void saveExport(TestCase testCase,
                            IntegrationConnection connection,
                            String exportedBy,
                            String organizationId,
                            String batchId) {
        testCaseExportRepository.save(TestCaseExport.builder()
            .testAutomationId(testCase.getTestAutomationId())
            .connection(connection)
            .exportStatus("EXPORTED")
            .exportDate(LocalDateTime.now())
            .exportedBy(exportedBy)
            .organizationId(organizationId)
            .executionBatchId(batchId)
            .sprintOrFolder("Sprint 42")
            .externalId("SQAI-" + UUID.randomUUID())
            .externalUrl("https://jira.example.com/browse/SQAI-1")
            .build());
    }
}
