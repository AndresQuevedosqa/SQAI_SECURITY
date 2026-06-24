package com.kraken.integration.v1;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.kraken.dto.requests.v1.ExportTestCasesRequestDTO;
import com.kraken.enums.Permission;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(OutputCaptureExtension.class)
class ExportSecurityIntegrationTest extends AbstractFeature06IntegrationTest {

    @Test
    void sec02_userFromAnotherOrganization_cannotReadExportStatusOfForeignCase() throws Exception {
        TestActor actorA = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );
        TestActor actorB = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );

        var connection = createJiraConnection(actorB, "qa", "sec02-secret");
        var libraryApplication = createLibraryApplication(actorB);
        var testCase = createReadyExportableCase(actorB, libraryApplication, "sec02");

        stubJiraHappyPath();

        ExportTestCasesRequestDTO request = new ExportTestCasesRequestDTO();
        request.setConnectionId(connection.getId());
        request.setSprintOrFolder("Sprint 42");
        request.setCases(java.util.List.of(new ExportTestCasesRequestDTO.ExportCasePayloadDTO(
            String.valueOf(testCase.getTestAutomationId()), "Test Case", "Test Description")));

        mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actorB.token(), request))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.operation_status").value("SUCCESS"));

        mockMvc.perform(get("/api/v1/test-cases/" + testCase.getTestAutomationId() + "/export-status")
                .header("Authorization", "Bearer " + actorA.token()))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.message").value("Test case not found: " + testCase.getTestAutomationId()));
    }

    @Test
    void sec03_exportLogs_doNotContainPlainSecret(CapturedOutput output) throws Exception {
        TestActor actor = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );

        String plainSecret = "sec03-plain-secret-should-not-leak";
        var connection = createJiraConnection(actor, "qa", plainSecret);
        var libraryApplication = createLibraryApplication(actor);
        var testCase = createReadyExportableCase(actor, libraryApplication, "sec03");

        stubJiraHappyPath();

        ExportTestCasesRequestDTO request = new ExportTestCasesRequestDTO();
        request.setConnectionId(connection.getId());
        request.setSprintOrFolder("Sprint 42");
        request.setCases(java.util.List.of(new ExportTestCasesRequestDTO.ExportCasePayloadDTO(
            String.valueOf(testCase.getTestAutomationId()), "Test Case", "Test Description")));

        mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), request))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.operation_status").value("SUCCESS"));

        String fullOutput = output.getOut() + output.getErr();
        assertThat(fullOutput).doesNotContain(plainSecret);
    }

    @Test
    void sec08_exportResponse_doesNotExposeLatestExportId() throws Exception {
        TestActor actor = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );
        var connection = createJiraConnection(actor, "qa", "sec08-secret");
        var libraryApplication = createLibraryApplication(actor);
        var testCase = createReadyExportableCase(actor, libraryApplication, "sec08");

        stubJiraHappyPath();

        ExportTestCasesRequestDTO request = new ExportTestCasesRequestDTO();
        request.setConnectionId(connection.getId());
        request.setSprintOrFolder("Sprint 42");
        request.setCases(java.util.List.of(new ExportTestCasesRequestDTO.ExportCasePayloadDTO(
            String.valueOf(testCase.getTestAutomationId()), "Test Case", "Test Description")));

        mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", actor.token(), request))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.execution_batch_id").isNotEmpty())
            .andExpect(jsonPath("$.latest_export_id").doesNotExist())
            .andExpect(jsonPath("$.results[0].latest_export_id").doesNotExist());

        var persisted = testCaseRepository.findById(testCase.getTestAutomationId()).orElseThrow();
        assertThat(persisted.getLatestExportId()).isNotBlank();
    }

    private void stubJiraHappyPath() {
        WIRE_MOCK.stubFor(WireMock.get(urlPathEqualTo("/rest/agile/1.0/board"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":1}]}")));
        WIRE_MOCK.stubFor(WireMock.get(urlPathEqualTo("/rest/agile/1.0/board/1/sprint"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":501,\"name\":\"Sprint 42\",\"state\":\"active\"}]}")));
        WIRE_MOCK.stubFor(WireMock.post(urlPathEqualTo("/rest/api/3/issue"))
            .willReturn(aResponse()
                .withStatus(201)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"key\":\"SQAI-123\",\"self\":\"https://jira.example.com/rest/api/3/issue/123\"}")));
    }
}