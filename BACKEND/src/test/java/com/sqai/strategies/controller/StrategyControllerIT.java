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
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
class StrategyControllerIT {
    private static final String STRATEGY_BASE_PATH = "/api/v1/strategies";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private N8nClient n8nClient;

    @MockBean
    private SecurityUtils securityUtils;

    @Test
    void fullLifecycle_createEditVersionReviewApproveExport() throws Exception {
        String creatorEmail = "analyst@sqasa.co";
        String qaLeadEmail = "lead@sqasa.co";
        String organizationId = "org-test-default-001";

        when(n8nClient.generateStrategy(any())).thenReturn("{\"scoring\":{\"coverage_pct\":82},\"scope\":[]}");

        stubSecurityContext(creatorEmail, organizationId);
        String creationResponse = mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", longInputText())
                .param("systemType", "web")
                .param("stack", "react")
                .param("nfrs", "performance", "security")
                .param("constraints", "no-external-apis")
                .with(user(creatorEmail).roles("ANALYST")))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.jobId").isNotEmpty())
            .andExpect(jsonPath("$.status").value("QUEUED"))
            .andReturn().getResponse().getContentAsString();
        String jobId = objectMapper.readTree(creationResponse).path("jobId").asText();
        Long strategyId = waitForCompletedJob(jobId, creatorEmail, organizationId);

        mockMvc.perform(get(STRATEGY_BASE_PATH + "/{id}", strategyId)
                .with(user(creatorEmail).roles("ANALYST")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value(strategyId))
            .andExpect(jsonPath("$.status").value("DRAFT"))
            .andExpect(jsonPath("$.version").value(1));

        String editedInput = longInputText() + " Texto adicional para confirmar versionado.";
        StrategyGenerationRequest editRequest = new StrategyGenerationRequest();
        editRequest.setInputText(editedInput);
        editRequest.setSystemType("web");
        editRequest.setStack("react");
        editRequest.setNfrs(new String[]{"performance", "security"});
        editRequest.setConstraints(new String[]{"no-external-apis"});

        mockMvc.perform(put(STRATEGY_BASE_PATH + "/{id}", strategyId)
                .with(user(creatorEmail).roles("ANALYST"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(editRequest)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.inputText").value(editedInput))
            .andExpect(jsonPath("$.version").value(2));

        mockMvc.perform(get(STRATEGY_BASE_PATH + "/{id}/versions", strategyId)
                .with(user(creatorEmail).roles("ANALYST")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].version", hasItem(1)))
            .andExpect(jsonPath("$[*].version", hasItem(2)));

        mockMvc.perform(get(STRATEGY_BASE_PATH + "/{id}/versions/{version}", strategyId, 2)
                .with(user(creatorEmail).roles("ANALYST")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.version").value(2));

        mockMvc.perform(post(STRATEGY_BASE_PATH + "/{id}/submit-review", strategyId)
                .with(user(creatorEmail).roles("ANALYST")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PENDING_REVIEW"));

        stubSecurityContext(qaLeadEmail, organizationId);
        mockMvc.perform(post(STRATEGY_BASE_PATH + "/{id}/review", strategyId)
                .with(user(qaLeadEmail).roles("QA_LEAD")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PENDING_REVIEW"))
            .andExpect(jsonPath("$.reviewedBy").value(qaLeadEmail));

        stubSecurityContext(qaLeadEmail, organizationId);
        mockMvc.perform(post(STRATEGY_BASE_PATH + "/{id}/approve", strategyId)
                .with(user(qaLeadEmail).roles("QA_LEAD")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.reviewedBy").value(qaLeadEmail));

        MvcResult exportResult = mockMvc.perform(get(STRATEGY_BASE_PATH + "/{id}/export", strategyId)
                .param("format", "md")
                .with(user(qaLeadEmail).roles("QA_LEAD")))
            .andExpect(status().isOk())
            .andExpect(header().string(HttpHeaders.CONTENT_TYPE, containsString("text/markdown")))
            .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("strategy-" + strategyId + "-v2.md")))
            .andReturn();

        String markdown = exportResult.getResponse().getContentAsString();
        Assertions.assertTrue(markdown.contains("# Estrategia de Pruebas"));
        Assertions.assertTrue(markdown.contains("- Estado: APPROVED"));
    }

    private Long waitForCompletedJob(String jobId, String username, String organizationId) throws Exception {
        for (int attempt = 0; attempt < 40; attempt++) {
            stubSecurityContext(username, organizationId);
            String body = mockMvc.perform(get(STRATEGY_BASE_PATH + "/jobs/{jobId}", jobId)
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
                Assertions.fail("Job fallo durante la generacion: " + error);
            }

            Thread.sleep(100);
        }

        Assertions.fail("Job no completo dentro del tiempo esperado");
        return null;
    }

    private void stubSecurityContext(String email, String organizationId) {
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(buildAuthenticatedUser(email, organizationId));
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
        return "Este es un texto de entrada suficientemente largo para cumplir con el minimo de caracteres requeridos "
            + "por la validacion del backend y poder ejecutar una prueba de integracion del ciclo completo de "
            + "generacion de estrategia, incluyendo versionado, revision, aprobacion y exportacion.";
    }
}
