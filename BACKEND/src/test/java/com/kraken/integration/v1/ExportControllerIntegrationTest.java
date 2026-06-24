package com.kraken.integration.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.tomakehurst.wiremock.stubbing.ServeEvent;
import com.kraken.dto.requests.v1.ExportTestCasesRequestDTO;
import com.kraken.enums.Permission;
import com.kraken.models.ExportAuditLog;
import com.kraken.models.TestCaseExport;
import com.kraken.repositories.ExportAuditLogRepository;
import com.kraken.repositories.TestCaseExportRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathMatching;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExportControllerIntegrationTest extends AbstractFeature06IntegrationTest {

    @Autowired
    private TestCaseExportRepository testCaseExportRepository;

    @Autowired
    private ExportAuditLogRepository exportAuditLogRepository;

    @Test
    void exportBatch_jiraHappyPath_persistsExportsLocksAuditAndADFPayload() throws Exception {
        TestActor actor = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );
        var connection = createJiraConnection(actor, "qa", "jira-secret");
        var libraryApplication = createLibraryApplication(actor);

        var cases = new ArrayList<com.kraken.models.TestCase>();
        for (int index = 1; index <= 5; index++) {
            cases.add(createReadyExportableCase(actor, libraryApplication, String.valueOf(index)));
        }

        WIRE_MOCK.stubFor(get(urlPathEqualTo("/rest/agile/1.0/board"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":1}]}")));
        WIRE_MOCK.stubFor(get(urlPathEqualTo("/rest/agile/1.0/board/1/sprint"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":501,\"name\":\"Sprint 42\",\"state\":\"active\"}]}")));
        WIRE_MOCK.stubFor(post(urlPathEqualTo("/rest/api/3/issue"))
            .willReturn(aResponse()
                .withStatus(201)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"key\":\"SQAI-123\",\"self\":\"https://jira.example.com/rest/api/3/issue/123\"}")));

        ExportTestCasesRequestDTO request = new ExportTestCasesRequestDTO();
        request.setConnectionId(connection.getId());
        request.setSprintOrFolder("Sprint 42");
        request.setCases(cases.stream()
            .map(tc -> new ExportTestCasesRequestDTO.ExportCasePayloadDTO(
                String.valueOf(tc.getTestAutomationId()), "Case " + tc.getRandomId().substring(0, 8), "Test Description"))
            .toList());
    request.setCases(cases.stream()
        .map(tc -> new ExportTestCasesRequestDTO.ExportCasePayloadDTO(
            String.valueOf(tc.getTestAutomationId()), "Case " + tc.getRandomId().substring(0, 8), "Test Description"))
        .toList());

        String responseBody = mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), request))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.cases_count").value(5))
            .andExpect(jsonPath("$.cases_success").value(5))
            .andExpect(jsonPath("$.cases_failed").value(0))
            .andExpect(jsonPath("$.operation_status").value("SUCCESS"))
            .andExpect(jsonPath("$.results.length()").value(5))
            .andReturn()
            .getResponse()
            .getContentAsString();

        JsonNode root = objectMapper.readTree(responseBody);
        String executionBatchId = root.path("execution_batch_id").asText();

        List<TestCaseExport> exportRecords = testCaseExportRepository.findByExecutionBatchIdAndOrganizationId(
            executionBatchId,
            actor.organization().getId()
        ); // Ensure repository method expects String organizationId
        assertThat(exportRecords).hasSize(5);
        assertThat(exportRecords)
            .allSatisfy(exportRecord -> {
                assertThat(exportRecord.getExportStatus()).isEqualTo("EXPORTED");
                assertThat(exportRecord.getSprintOrFolder()).isEqualTo("Sprint 42");
            });

        for (var testCase : cases) {
            var persisted = testCaseRepository.findById(testCase.getTestAutomationId()).orElseThrow();
            assertThat(persisted.getLocked()).isTrue();
            assertThat(persisted.getLatestExportId()).isNotBlank();
            assertThat(exportRecords.stream().map(TestCaseExport::getId)).contains(persisted.getLatestExportId());
        }

        ExportAuditLog auditLog = exportAuditLogRepository.findByExecutionBatchId(executionBatchId).orElseThrow();
        assertThat(auditLog.getOperationStatus()).isEqualTo("SUCCESS");
        assertThat(auditLog.getCasesSuccess()).isEqualTo(5);
        assertThat(auditLog.getCasesFailed()).isEqualTo(0);
        assertThat(auditLog.getConnection().getId()).isEqualTo(connection.getId());

        List<ServeEvent> issueRequests = WIRE_MOCK.getAllServeEvents().stream()
            .filter(event -> "/rest/api/3/issue".equals(event.getRequest().getUrl()))
            .toList();
        assertThat(issueRequests).hasSize(5);

        JsonNode payload = objectMapper.readTree(issueRequests.get(0).getRequest().getBodyAsString());
        assertThat(payload.path("fields").path("summary").asText()).startsWith("Case ");
        assertThat(payload.path("fields").path("description").path("type").asText()).isEqualTo("doc");
        assertThat(payload.path("fields").path("customfield_sqai_steps").path("type").asText()).isEqualTo("doc");
        assertThat(payload.path("fields").path("customfield_sqai_steps").path("content").get(0).path("type").asText())
            .isEqualTo("table");
    }
}