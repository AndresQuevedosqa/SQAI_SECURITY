package com.kraken.integration.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.kraken.dto.requests.v1.ExportTestCasesRequestDTO;
import com.kraken.dto.requests.v1.RetryExportRequestDTO;
import com.kraken.dto.requests.v1.UnlockTestCaseRequestDTO;
import com.kraken.enums.Permission;
import com.kraken.models.ExportAuditLog;
import com.kraken.models.Role;
import com.kraken.models.TestCaseExport;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.repositories.ExportAuditLogRepository;
import com.kraken.repositories.TestCaseExportRepository;
import com.kraken.services.v1.ExportService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExportRecoveryAndErrorsIntegrationTest extends AbstractFeature06IntegrationTest {

    @Autowired
    private ExportService exportService;

    @Autowired
    private TestCaseExportRepository testCaseExportRepository;

    @Autowired
    private ExportAuditLogRepository exportAuditLogRepository;

    @BeforeEach
    void enforceSingleThreadedExportFlow() {
        ReflectionTestUtils.setField(exportService, "concurrency", 1);
    }

    @Test
    void retryExport_afterFailedFirstAttempt_createsNewExportAndLocksCase() throws Exception {
        TestActor actor = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );

        var connection = createJiraConnection(actor, "qa", "jira-secret");
        var libraryApplication = createLibraryApplication(actor);
        var testCase = createReadyExportableCase(actor, libraryApplication, "retry-1");

        stubValidDestination("Sprint 42");
        WIRE_MOCK.stubFor(post(urlPathEqualTo("/rest/api/3/issue"))
            .willReturn(aResponse().withStatus(401).withHeader("Content-Type", "application/json")));

        ExportTestCasesRequestDTO firstRequest = new ExportTestCasesRequestDTO();
        firstRequest.setConnectionId(connection.getId());
        firstRequest.setSprintOrFolder("Sprint 42");
        firstRequest.setCases(List.of(new ExportTestCasesRequestDTO.ExportCasePayloadDTO(
            String.valueOf(testCase.getTestAutomationId()), "Test Case", "Test Description")));

        String firstResponseBody = mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), firstRequest))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cases_success").value(0))
            .andExpect(jsonPath("$.cases_failed").value(1))
            .andReturn()
            .getResponse()
            .getContentAsString();

        String batchId = objectMapper.readTree(firstResponseBody).path("execution_batch_id").asText();

        WIRE_MOCK.resetAll();
        stubValidDestination("Sprint 42");
        stubAssignToSprintSuccess();
        WIRE_MOCK.stubFor(post(urlPathEqualTo("/rest/api/3/issue"))
            .willReturn(aResponse()
                .withStatus(201)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"key\":\"SQAI-999\",\"self\":\"https://jira.example.com/rest/api/3/issue/999\"}")));

        RetryExportRequestDTO retryRequest = new RetryExportRequestDTO();
        retryRequest.setExecutionBatchId(batchId);
        retryRequest.setTestAutomationId(testCase.getTestAutomationId());

        mockMvc.perform(authenticatedPost("/api/v1/test-cases/" + testCase.getTestAutomationId() + "/retry-export", actor.token(), retryRequest))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("EXPORTED"))
            .andExpect(jsonPath("$.external_id").value("SQAI-999"));

        List<TestCaseExport> history = testCaseExportRepository
            .findByTestAutomationIdAndOrganizationIdOrderByExportDateDesc(String.valueOf(testCase.getTestAutomationId()), actor.organization().getId());

        assertThat(history).hasSize(2);
        assertThat(history.stream().map(TestCaseExport::getExportStatus)).contains("EXPORTED", "EXPORT_ERROR");

        var persisted = testCaseRepository.findById(testCase.getTestAutomationId()).orElseThrow();
        assertThat(persisted.getLocked()).isFalse();
        assertThat(persisted.getLatestExportId()).isNull();
    }

    @Test
    void unlockThenReExport_createsSecondSuccessfulExportRecord() throws Exception {
        TestActor actor = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );
        TestActor adminActor = createAdminActor();

        var connection = createJiraConnection(actor, "qa", "jira-secret");
        var libraryApplication = createLibraryApplication(actor);
        var testCase = createReadyExportableCase(actor, libraryApplication, "unlock-1");

        stubValidDestination("Sprint 42");
        stubAssignToSprintSuccess();
        WIRE_MOCK.stubFor(post(urlPathEqualTo("/rest/api/3/issue"))
            .willReturn(aResponse()
                .withStatus(201)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"key\":\"SQAI-123\",\"self\":\"https://jira.example.com/rest/api/3/issue/123\"}")));

        ExportTestCasesRequestDTO firstRequest = new ExportTestCasesRequestDTO();
        firstRequest.setConnectionId(connection.getId());
        firstRequest.setSprintOrFolder("Sprint 42");
        firstRequest.setCases(List.of(new ExportTestCasesRequestDTO.ExportCasePayloadDTO(
            String.valueOf(testCase.getTestAutomationId()), "Test Case", "Test Description")));

        mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), firstRequest))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cases_success").value(1));

        UnlockTestCaseRequestDTO unlockRequest = new UnlockTestCaseRequestDTO();
        unlockRequest.setUnlockReason("Need to update the case and export again");

        mockMvc.perform(authenticatedPost("/api/v1/test-cases/" + testCase.getTestAutomationId() + "/unlock", adminActor.token(), unlockRequest))
            .andExpect(status().isConflict());

        var editable = testCaseRepository.findById(testCase.getTestAutomationId()).orElseThrow();
        editable.setReady(true);
        testCaseRepository.saveAndFlush(editable);

        WIRE_MOCK.resetAll();
        stubValidDestination("Sprint 42");
        stubAssignToSprintSuccess();
        WIRE_MOCK.stubFor(post(urlPathEqualTo("/rest/api/3/issue"))
            .willReturn(aResponse()
                .withStatus(201)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"key\":\"SQAI-124\",\"self\":\"https://jira.example.com/rest/api/3/issue/124\"}")));

        mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), firstRequest))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cases_success").value(1));

        List<TestCaseExport> history = testCaseExportRepository
            .findByTestAutomationIdAndOrganizationIdOrderByExportDateDesc(String.valueOf(testCase.getTestAutomationId()), actor.organization().getId());

        assertThat(history).hasSize(2);
        assertThat(history.stream().map(TestCaseExport::getExportStatus)).allMatch("EXPORTED"::equals);

        var persisted = testCaseRepository.findById(testCase.getTestAutomationId()).orElseThrow();
        assertThat(persisted.getLocked()).isFalse();
        assertThat(persisted.getLatestExportId()).isNull();
    }

    @Test
    void authFailureInBatch_marksRemainingAsFailed_andAuditIsPartial() throws Exception {
        TestActor actor = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );

        var connection = createJiraConnection(actor, "qa", "jira-secret");
        var libraryApplication = createLibraryApplication(actor);

        var cases = List.of(
            createReadyExportableCase(actor, libraryApplication, "auth-1"),
            createReadyExportableCase(actor, libraryApplication, "auth-2"),
            createReadyExportableCase(actor, libraryApplication, "auth-3"),
            createReadyExportableCase(actor, libraryApplication, "auth-4"),
            createReadyExportableCase(actor, libraryApplication, "auth-5")
        );

        stubValidDestination("Sprint 42");
        WIRE_MOCK.stubFor(post(urlPathEqualTo("/rest/api/3/issue"))
            .inScenario("auth-then-fail")
            .whenScenarioStateIs("Started")
            .willSetStateTo("auth-failed")
            .willReturn(aResponse()
                .withStatus(201)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"key\":\"SQAI-OK\",\"self\":\"https://jira.example.com/rest/api/3/issue/ok\"}")));

        WIRE_MOCK.stubFor(post(urlPathEqualTo("/rest/api/3/issue"))
            .inScenario("auth-then-fail")
            .whenScenarioStateIs("auth-failed")
            .willReturn(aResponse().withStatus(401).withHeader("Content-Type", "application/json")));

        ExportTestCasesRequestDTO request = new ExportTestCasesRequestDTO();
        request.setConnectionId(connection.getId());
        request.setSprintOrFolder("Sprint 42");
        request.setCases(cases.stream()
            .map(tc -> new ExportTestCasesRequestDTO.ExportCasePayloadDTO(
                String.valueOf(tc.getTestAutomationId()), "Test Case", "Test Description"))
            .toList());

        String responseBody = mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), request))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.operation_status").value("PARTIAL"))
            .andExpect(jsonPath("$.cases_success").value(1))
            .andExpect(jsonPath("$.cases_failed").value(4))
            .andReturn()
            .getResponse()
            .getContentAsString();

        JsonNode root = objectMapper.readTree(responseBody);
        String batchId = root.path("execution_batch_id").asText();

        ExportAuditLog audit = exportAuditLogRepository.findByExecutionBatchId(batchId).orElseThrow();
        assertThat(audit.getOperationStatus()).isEqualTo("PARTIAL");
        assertThat(audit.getCasesSuccess()).isEqualTo(1);
        assertThat(audit.getCasesFailed()).isEqualTo(4);
    }

    @Test
    void invalidSprint_returns422_andDoesNotCreateExportRecords() throws Exception {
        TestActor actor = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );

        var connection = createJiraConnection(actor, "qa", "jira-secret");
        var libraryApplication = createLibraryApplication(actor);
        var testCase = createReadyExportableCase(actor, libraryApplication, "missing-sprint");

        WIRE_MOCK.stubFor(get(urlPathEqualTo("/rest/agile/1.0/board"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":1}]}")));

        WIRE_MOCK.stubFor(get(urlPathEqualTo("/rest/agile/1.0/board/1/sprint"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":777,\"name\":\"Some Other Sprint\",\"state\":\"active\"}]}")));

        ExportTestCasesRequestDTO request = new ExportTestCasesRequestDTO();
        request.setConnectionId(connection.getId());
        request.setSprintOrFolder("Sprint 42");
        request.setCases(List.of(new ExportTestCasesRequestDTO.ExportCasePayloadDTO(
            String.valueOf(testCase.getTestAutomationId()), "Test Case", "Test Description")));

        mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), request))
            .andExpect(status().isUnprocessableEntity());

        List<TestCaseExport> history = testCaseExportRepository
            .findByTestAutomationIdAndOrganizationIdOrderByExportDateDesc(String.valueOf(testCase.getTestAutomationId()), actor.organization().getId());
        assertThat(history).isEmpty();
    }

    @Test
    void lockedAndKrakenCases_return400_andDoNotCallProvider() throws Exception {
        TestActor actor = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );

        var connection = createJiraConnection(actor, "qa", "jira-secret");
        var libraryApplication = createLibraryApplication(actor);

        var lockedCase = createReadyExportableCase(actor, libraryApplication, "locked-case");
        lockedCase.setLocked(true);
        testCaseRepository.saveAndFlush(lockedCase);

        var krakenCase = createReadyExportableCase(actor, libraryApplication, "kraken-case");
        krakenCase.setModuleType("KRAKEN");
        krakenCase.setReady(true);
        testCaseRepository.saveAndFlush(krakenCase);

        ExportTestCasesRequestDTO lockedRequest = new ExportTestCasesRequestDTO();
        lockedRequest.setConnectionId(connection.getId());
        lockedRequest.setSprintOrFolder("Sprint 42");
        lockedRequest.setCases(List.of(new ExportTestCasesRequestDTO.ExportCasePayloadDTO(
            String.valueOf(lockedCase.getTestAutomationId()), "Test Case", "Test Description")));

        mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), lockedRequest))
            .andExpect(status().isUnprocessableEntity());

        ExportTestCasesRequestDTO krakenRequest = new ExportTestCasesRequestDTO();
        krakenRequest.setConnectionId(connection.getId());
        krakenRequest.setSprintOrFolder("Sprint 42");
        krakenRequest.setCases(List.of(new ExportTestCasesRequestDTO.ExportCasePayloadDTO(
            String.valueOf(krakenCase.getTestAutomationId()), "Test Case", "Test Description")));

        mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), krakenRequest))
            .andExpect(status().isUnprocessableEntity());

        assertThat(WIRE_MOCK.getAllServeEvents())
            .noneMatch(event -> event.getRequest().getUrl().startsWith("/rest/api/3/issue"));
    }

    private void stubValidDestination(String sprintName) {
        WIRE_MOCK.stubFor(get(urlPathEqualTo("/rest/agile/1.0/board"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":1}]}")));

        WIRE_MOCK.stubFor(get(urlPathEqualTo("/rest/agile/1.0/board/1/sprint"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":501,\"name\":\"" + sprintName + "\",\"state\":\"active\"}]}")));
    }

    private void stubAssignToSprintSuccess() {
        WIRE_MOCK.stubFor(post(urlPathEqualTo("/rest/agile/1.0/sprint/501/issue"))
            .willReturn(aResponse().withStatus(204)));
    }

    private TestActor createAdminActor() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        Role adminRole = roleRepository.findByName("ADMIN")
            .orElseGet(() -> roleRepository.save(Role.builder()
                .name("ADMIN")
                .description("Integration test admin role")
                .permissions(new HashSet<>())
                .build()));

        User user = userRepository.save(User.builder()
            .username("admin_feat06_" + suffix)
            .email("admin_feat06_" + suffix + "@example.com")
            .password("test-password")
            .tokenVersion(0)
            .accountVerified(true)
            .active(true)
            .roles(new HashSet<>(Set.of(adminRole)))
            .build());

        var organization = organizationRepository.save(com.kraken.models.Organization.builder()
            .name("FEAT06 Admin Org " + suffix)
            .slug("feat06-admin-org-" + suffix)
            .description("Integration tests")
            .active(1)
            .build());

        userOrganizationRepository.save(UserOrganization.builder()
            .user(user)
            .organization(organization)
            .isDefault(true)
            .build());

        String token = jwtUtil.generateToken(user.getEmail(), adminRole.getName(), user.getTokenVersion());
        return new TestActor(token, user, organization);
    }
}
