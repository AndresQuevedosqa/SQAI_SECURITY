package com.sqai.strategies.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.KrakenHydraApplication;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.utilities.SecurityUtils;
import com.sqai.strategies.dto.StrategyGenerationRequest;
import com.sqai.strategies.entity.Strategy;
import com.sqai.strategies.entity.StrategyGenerationJob;
import com.sqai.strategies.repository.StrategyAuditRepository;
import com.sqai.strategies.repository.StrategyGenerationJobRepository;
import com.sqai.strategies.repository.StrategyRepository;
import com.sqai.strategies.repository.StrategyVersionRepository;
import com.sqai.strategies.service.N8nClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Date;
import java.util.Set;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DisplayName("TEST-08: Seguridad cross-tenant y permisos por rol")
class StrategySecurityIT {
    private static final String STRATEGY_BASE_PATH = "/api/v1/strategies";
    private static final String ORG_ALPHA = "org-alpha";
    private static final String ORG_BETA = "org-beta";
    private static final String ANALYST_ALPHA = "analyst.alpha@test.com";
    private static final String ANALYST_ALPHA_2 = "analyst.alpha.2@test.com";
    private static final String ANALYST_BETA = "analyst.beta@test.com";
    private static final String PRODUCT_OWNER = "po.alpha@test.com";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private StrategyRepository strategyRepository;

    @Autowired
    private StrategyVersionRepository strategyVersionRepository;

    @Autowired
    private StrategyAuditRepository strategyAuditRepository;

    @Autowired
    private StrategyGenerationJobRepository strategyGenerationJobRepository;

    @MockBean
    private SecurityUtils securityUtils;

    @MockBean
    private N8nClient n8nClient;

    @BeforeEach
    void cleanDatabase() {
        strategyAuditRepository.deleteAll();
        strategyVersionRepository.deleteAll();
        strategyGenerationJobRepository.deleteAll();
        strategyRepository.deleteAll();
    }

    @Test
    void listStrategies_filtersByOrganizationFromJwt() throws Exception {
        Strategy alphaStrategy = persistStrategy("DRAFT", ANALYST_ALPHA, ORG_ALPHA);
        persistStrategy("APPROVED", ANALYST_BETA, ORG_BETA);

        stubSecurityContext(ANALYST_ALPHA, ORG_ALPHA);

        mockMvc.perform(get(STRATEGY_BASE_PATH)
                .with(user(ANALYST_ALPHA).roles("ANALYST")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].id").value(alphaStrategy.getId()))
            .andExpect(jsonPath("$[0].orgId").value(ORG_ALPHA));
    }

    @Test
    void getStrategy_fromAnotherOrganization_returns404() throws Exception {
        Strategy alphaStrategy = persistStrategy("DRAFT", ANALYST_ALPHA, ORG_ALPHA);
        stubSecurityContext(ANALYST_BETA, ORG_BETA);

        mockMvc.perform(get(STRATEGY_BASE_PATH + "/{id}", alphaStrategy.getId())
                .with(user(ANALYST_BETA).roles("ANALYST")))
            .andExpect(status().isNotFound());
    }

    @Test
    void editStrategy_fromAnotherAnalystInSameOrg_returns403WithErr11() throws Exception {
        Strategy alphaStrategy = persistStrategy("DRAFT", ANALYST_ALPHA, ORG_ALPHA);
        stubSecurityContext(ANALYST_ALPHA_2, ORG_ALPHA);

        StrategyGenerationRequest request = new StrategyGenerationRequest();
        request.setInputText(longInputText() + " cambio controlado");
        request.setSystemType("web");
        request.setStack("react");
        request.setNfrs(new String[]{"security"});
        request.setConstraints(new String[]{"jwt-org-only"});

        mockMvc.perform(put(STRATEGY_BASE_PATH + "/{id}", alphaStrategy.getId())
                .with(user(ANALYST_ALPHA_2).roles("ANALYST"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request)))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.message").value("Solo puedes editar estrategias que tú mismo creaste."));
    }

    @Test
    void generateStrategy_asProductOwner_returns403() throws Exception {
        stubSecurityContext(PRODUCT_OWNER, ORG_ALPHA);

        mockMvc.perform(multipart(STRATEGY_BASE_PATH)
                .param("inputText", longInputText())
                .param("systemType", "web")
                .param("stack", "react")
                .with(user(PRODUCT_OWNER).roles("PRODUCT_OWNER")))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403));
    }

    @Test
    void approveStrategy_withoutQaLeadRole_returns403() throws Exception {
        Strategy strategy = persistStrategy("PENDING_REVIEW", ANALYST_ALPHA, ORG_ALPHA);
        strategy.setReviewedAt(new Date());
        strategyRepository.save(strategy);
        stubSecurityContext(ANALYST_ALPHA_2, ORG_ALPHA);

        mockMvc.perform(post(STRATEGY_BASE_PATH + "/{id}/approve", strategy.getId())
                .with(user(ANALYST_ALPHA_2).roles("ANALYST")))
            .andExpect(status().isForbidden());
    }

    @Test
    void generationJob_isVisibleOnlyToCreator() throws Exception {
        StrategyGenerationJob job = new StrategyGenerationJob();
        job.setId("job-cross-tenant-1");
        job.setStatus("QUEUED");
        job.setCreatedBy(ANALYST_ALPHA);
        job.setOrgId(ORG_ALPHA);
        job.setProgressPct(0);
        job.setCurrentStage("QUEUED");
        strategyGenerationJobRepository.save(job);

        mockMvc.perform(get(STRATEGY_BASE_PATH + "/jobs/{jobId}", job.getId())
                .with(user(ANALYST_ALPHA_2).roles("ANALYST")))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403));
    }

    private Strategy persistStrategy(String status, String createdBy, String orgId) {
        Strategy strategy = new Strategy();
        strategy.setStatus(status);
        strategy.setVersion(1);
        strategy.setCreatedBy(createdBy);
        strategy.setOrgId(orgId);
        strategy.setInputText(longInputText());
        strategy.setSystemType("web");
        strategy.setStack("react");
        strategy.setNfrs("[\"security\"]");
        strategy.setConstraints("[\"jwt-org-only\"]");
        strategy.setOutput("{\"scoring\":{\"coverage_pct\":85}}");
        strategy.setCreatedAt(new Date());
        strategy.setUpdatedAt(new Date());
        return strategyRepository.save(strategy);
    }

    private void stubSecurityContext(String email, String organizationId) {
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(buildAuthenticatedUser(email, organizationId));
    }

    private User buildAuthenticatedUser(String email, String organizationId) {
        Organization organization = Organization.builder()
            .id(organizationId)
            .name("Security Test Org")
            .slug(organizationId)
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
        return "Este texto cumple con el minimo requerido para generar una estrategia y validar seguridad por organizacion "
            + "sin depender de datos externos ni de un proveedor real durante las pruebas de integracion del backend.";
    }
}
