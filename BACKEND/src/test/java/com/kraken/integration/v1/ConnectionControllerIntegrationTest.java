package com.kraken.integration.v1;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.kraken.dto.requests.v1.CreateIntegrationConnectionRequestDTO;
import com.kraken.dto.requests.v1.UpdateConnectionStatusRequestDTO;
import com.kraken.services.v1.ConnectionValidationService;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ConnectionControllerIntegrationTest extends AbstractFeature06IntegrationTest {

    @Test
    void createConnection_jiraValid_persistsEncryptedSecret_andOmitsCredentialFields() throws Exception {
        TestActor actor = createActor(com.kraken.enums.Permission.EXTERNAL_INTEGRATIONS_INDEX);

        WIRE_MOCK.stubFor(WireMock.get(urlEqualTo("/rest/api/3/myself"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"accountId\":\"user-1\"}")));

        CreateIntegrationConnectionRequestDTO request = new CreateIntegrationConnectionRequestDTO();
        request.setProvider("jira");
        request.setBaseUrl(providerBaseUrl());
        request.setProject("SQAi Project");
        request.setProjectKey("SQAI");
        request.setEnvironment("qa");
        request.setEmail("jira@example.com");
        request.setCredentialType("api_token");
        request.setSecret("super-secret-token");

        mockMvc.perform(authenticatedPost("/api/v1/integrations/connections", actor.token(), request))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.provider").value("jira"))
            .andExpect(jsonPath("$.environment").value("qa"))
            .andExpect(jsonPath("$.project").value("SQAi Project"))
            .andExpect(jsonPath("$.project_key").value("SQAI"))
            .andExpect(jsonPath("$.base_url").value(providerBaseUrl()))
            .andExpect(jsonPath("$.email").value("jira@example.com"))
            .andExpect(jsonPath("$.secret").doesNotExist())
            .andExpect(jsonPath("$.encrypted_secret").doesNotExist())
            .andExpect(jsonPath("$.iv").doesNotExist())
            .andExpect(jsonPath("$.credential_type").doesNotExist());

        var connections = findConnectionsByOrg(actor.organization().getId());
        assertThat(connections).hasSize(1);
        assertThat(connections.get(0).getEncryptedSecret()).isNotEqualTo("super-secret-token");
        assertThat(connections.get(0).getActiveKey()).isNotBlank();

        WIRE_MOCK.verify(1, getRequestedFor(urlEqualTo("/rest/api/3/myself")));
    }

    @Test
    void createConnection_invalidCredentials_returnsBadRequest_andDoesNotInsert() throws Exception {
        TestActor actor = createActor(com.kraken.enums.Permission.EXTERNAL_INTEGRATIONS_INDEX);

        WIRE_MOCK.stubFor(WireMock.get(urlEqualTo("/rest/api/3/myself"))
            .willReturn(aResponse().withStatus(401)));

        CreateIntegrationConnectionRequestDTO request = new CreateIntegrationConnectionRequestDTO();
        request.setProvider("jira");
        request.setBaseUrl(providerBaseUrl());
        request.setProject("SQAi Project");
        request.setProjectKey("SQAI");
        request.setEnvironment("qa");
        request.setEmail("jira@example.com");
        request.setCredentialType("api_token");
        request.setSecret("wrong-secret");

        mockMvc.perform(authenticatedPost("/api/v1/integrations/connections", actor.token(), request))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value(ConnectionValidationService.MESSAGE_INVALID_CREDENTIALS));

        assertThat(findConnectionsByOrg(actor.organization().getId())).isEmpty();
        WIRE_MOCK.verify(1, getRequestedFor(urlEqualTo("/rest/api/3/myself")));
    }

    @Test
    void createConnection_secondActiveSameProviderAndEnvironment_returnsConflict() throws Exception {
        TestActor actor = createActor(com.kraken.enums.Permission.EXTERNAL_INTEGRATIONS_INDEX);
        createJiraConnection(actor, "qa", "existing-secret");

        CreateIntegrationConnectionRequestDTO request = new CreateIntegrationConnectionRequestDTO();
        request.setProvider("jira");
        request.setBaseUrl(providerBaseUrl());
        request.setProject("SQAi Project");
        request.setProjectKey("SQAI");
        request.setEnvironment("qa");
        request.setEmail("jira@example.com");
        request.setCredentialType("api_token");
        request.setSecret("new-secret");

        mockMvc.perform(authenticatedPost("/api/v1/integrations/connections", actor.token(), request))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.message").value("Ya existe una conexión activa para provider+environment"));

        assertThat(findConnectionsByOrg(actor.organization().getId())).hasSize(1);
        WIRE_MOCK.verify(0, getRequestedFor(urlEqualTo("/rest/api/3/myself")));
    }

    @Test
    void disableThenCreateNew_sameProviderAndEnvironment_succeedsWithNewActiveKey() throws Exception {
        TestActor actor = createActor(com.kraken.enums.Permission.EXTERNAL_INTEGRATIONS_INDEX);
        var firstConnection = createJiraConnection(actor, "qa", "first-secret");

        UpdateConnectionStatusRequestDTO statusRequest = new UpdateConnectionStatusRequestDTO();
        statusRequest.setStatus("disabled");

        mockMvc.perform(authenticatedPatch(
                "/api/v1/integrations/connections/" + firstConnection.getId() + "/status",
                actor.token(),
                statusRequest))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("disabled"));

        WIRE_MOCK.stubFor(WireMock.get(urlEqualTo("/rest/api/3/myself"))
            .willReturn(aResponse().withStatus(200).withBody("{\"accountId\":\"user-1\"}")));

        mockMvc.perform(authenticatedPost(
                "/api/v1/integrations/connections",
                actor.token(),
                Map.of(
                    "provider", "jira",
                    "base_url", providerBaseUrl(),
                    "project", "SQAi Project",
                    "project_key", "SQAI",
                    "environment", "qa",
                    "email", "jira@example.com",
                    "credential_type", "api_token",
                    "secret", "second-secret"
                )))
            .andExpect(status().isCreated());

        var connections = findConnectionsByOrg(actor.organization().getId());
        assertThat(connections).hasSize(2);

        var disabledConnection = connections.stream()
            .filter(connection -> connection.getId().equals(firstConnection.getId()))
            .findFirst()
            .orElseThrow();
        var newActiveConnection = connections.stream()
            .filter(connection -> !connection.getId().equals(firstConnection.getId()))
            .findFirst()
            .orElseThrow();

        assertThat(disabledConnection.getStatus()).isEqualTo("disabled");
        assertThat(disabledConnection.getActiveKey()).isNull();
        assertThat(newActiveConnection.getStatus()).isEqualTo("enabled");
        assertThat(newActiveConnection.getActiveKey()).isNotBlank();

        WIRE_MOCK.verify(1, getRequestedFor(urlEqualTo("/rest/api/3/myself")));
    }

    @Test
    void sec01_userFromAnotherOrganization_cannotSeeConnectionsOrActiveConnections() throws Exception {
        TestActor actorA = createActor(com.kraken.enums.Permission.EXTERNAL_INTEGRATIONS_INDEX);
        TestActor actorB = createActor(com.kraken.enums.Permission.EXTERNAL_INTEGRATIONS_INDEX);
        createJiraConnection(actorB, "qa", "org-b-secret");

        mockMvc.perform(get("/api/v1/integrations/connections")
                .header("Authorization", "Bearer " + actorA.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/v1/integrations/connections/active")
                .header("Authorization", "Bearer " + actorA.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(get("/api/v1/integrations/connections")
                .header("Authorization", "Bearer " + actorB.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void sec07_listConnections_responseOmitsActiveKeyAndCredentialFields() throws Exception {
        TestActor actor = createActor(com.kraken.enums.Permission.EXTERNAL_INTEGRATIONS_INDEX);
        createJiraConnection(actor, "qa", "sec07-secret");

        mockMvc.perform(get("/api/v1/integrations/connections")
                .header("Authorization", "Bearer " + actor.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].provider").value("jira"))
            .andExpect(jsonPath("$[0].active_key").doesNotExist())
            .andExpect(jsonPath("$[0].encrypted_secret").doesNotExist())
            .andExpect(jsonPath("$[0].iv").doesNotExist())
            .andExpect(jsonPath("$[0].secret").doesNotExist());
    }

    @Test
    void getConnectionDestinations_jira_returnsSprintOptions() throws Exception {
        TestActor actor = createActor(com.kraken.enums.Permission.EXTERNAL_INTEGRATIONS_INDEX);
        var connection = createJiraConnection(actor, "qa", "destinations-secret");

        WIRE_MOCK.stubFor(WireMock.get(urlEqualTo("/rest/agile/1.0/board?projectKeyOrId=SQAI"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":1,\"name\":\"SQAI Board\"}]}")));

        WIRE_MOCK.stubFor(WireMock.get(urlPathEqualTo("/rest/agile/1.0/board/1/sprint"))
            .withQueryParam("state", WireMock.equalTo("active,future,closed"))
            .withQueryParam("maxResults", WireMock.equalTo("100"))
            .willReturn(aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{" +
                    "\"id\":501,\"name\":\"Sprint 42\",\"state\":\"active\"}]}")));

        mockMvc.perform(get("/api/v1/integrations/connections/" + connection.getId() + "/destinations")
                .header("Authorization", "Bearer " + actor.token()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value("501"))
            .andExpect(jsonPath("$[0].name").value("Sprint 42"))
            .andExpect(jsonPath("$[0].type").value("sprint"))
            .andExpect(jsonPath("$[0].state").value("active"))
            .andExpect(jsonPath("$[0].display_name").value("Sprint 42 (active)"))
            .andExpect(jsonPath("$[0].selectable").value(true));
    }

    @Test
    void unknownConnectionsRoute_returnsNotFoundInsteadOfInternalServerError() throws Exception {
        TestActor actor = createActor(com.kraken.enums.Permission.EXTERNAL_INTEGRATIONS_INDEX);

        mockMvc.perform(get("/api/v1/integrations/connections/unknown/destinations/missing")
                .header("Authorization", "Bearer " + actor.token()))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.message").value("Recurso no encontrado"))
            .andExpect(jsonPath("$.status").value(404));
    }
}