package com.sqai.strategies.controller;

import com.kraken.KrakenHydraApplication;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.utilities.SecurityUtils;
import com.sqai.strategies.entity.Strategy;
import com.sqai.strategies.entity.StrategyAudit;
import com.sqai.strategies.entity.StrategyComment;
import com.sqai.strategies.entity.StrategyGenerationJob;
import com.sqai.strategies.entity.StrategyVersion;
import com.sqai.strategies.repository.StrategyAuditRepository;
import com.sqai.strategies.repository.StrategyCommentRepository;
import com.sqai.strategies.repository.StrategyGenerationJobRepository;
import com.sqai.strategies.repository.StrategyRepository;
import com.sqai.strategies.repository.StrategyVersionRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
@DisplayName("TEST-09: Performance e índices (estrategias)")
class StrategyPerformanceIT {
    private static final String STRATEGY_BASE_PATH = "/api/v1/strategies";
    private static final String ORG_ID = "org-perf-001";
    private static final String ANALYST_EMAIL = "perf.analyst@sqasa.co";

    private static final boolean STRICT_PERF = Boolean.parseBoolean(
        System.getProperty("perf.strict", System.getenv().getOrDefault("CI", "false"))
    );

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StrategyRepository strategyRepository;

    @Autowired
    private StrategyVersionRepository strategyVersionRepository;

    @Autowired
    private StrategyAuditRepository strategyAuditRepository;

    @Autowired
    private StrategyCommentRepository strategyCommentRepository;

    @Autowired
    private StrategyGenerationJobRepository strategyGenerationJobRepository;

    @MockBean
    private SecurityUtils securityUtils;

    @BeforeEach
    void cleanData() {
        strategyAuditRepository.deleteAll();
        strategyCommentRepository.deleteAll();
        strategyVersionRepository.deleteAll();
        strategyGenerationJobRepository.deleteAll();
        strategyRepository.deleteAll();
    }

    @Test
    @DisplayName("TEST-09A: P95 de GET /strategies con dataset controlado")
    void test09a_listStrategies_p95WithinLaptopBudget() throws Exception {
        int datasetSize = Integer.getInteger("test09.list.dataset", 300);
        int warmupRequests = Integer.getInteger("test09.list.warmup", 4);
        int measuredRequests = Integer.getInteger("test09.list.runs", 12);

        seedStrategies(datasetSize, ORG_ID, ANALYST_EMAIL);
        stubSecurityContext(ANALYST_EMAIL, ORG_ID);

        for (int i = 0; i < warmupRequests; i++) {
            mockMvc.perform(get(STRATEGY_BASE_PATH)
                    .with(user(ANALYST_EMAIL).roles("ANALYST")))
                .andExpect(status().isOk());
        }

        List<Long> durations = new ArrayList<>();
        for (int i = 0; i < measuredRequests; i++) {
            long start = System.nanoTime();
            mockMvc.perform(get(STRATEGY_BASE_PATH)
                    .with(user(ANALYST_EMAIL).roles("ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(datasetSize));
            durations.add(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        }

        long p95 = percentile(durations, 0.95d);
        long p50 = percentile(durations, 0.50d);

        long p95Budget = perfBudget(300L, 1400L);
        long p50Budget = perfBudget(180L, 800L);

        System.out.printf(Locale.ROOT,
            "[TEST-09A] dataset=%d warmup=%d runs=%d p50=%dms p95=%dms budgetP50=%dms budgetP95=%dms%n",
            datasetSize, warmupRequests, measuredRequests, p50, p95, p50Budget, p95Budget);

        assertThat(p95).isLessThanOrEqualTo(p95Budget);
        assertThat(p50).isLessThanOrEqualTo(p50Budget);
    }

    @Test
    @DisplayName("TEST-09B: P95 de GET /strategies/{id}/versions con dataset controlado")
    void test09b_versions_p95WithinLaptopBudget() throws Exception {
        int versionsCount = Integer.getInteger("test09.versions.dataset", 50);
        int warmupRequests = Integer.getInteger("test09.versions.warmup", 4);
        int measuredRequests = Integer.getInteger("test09.versions.runs", 15);

        Strategy strategy = seedSingleStrategy(ORG_ID, ANALYST_EMAIL, "PENDING_REVIEW");
        seedVersions(strategy.getId(), versionsCount, ORG_ID, ANALYST_EMAIL);
        stubSecurityContext(ANALYST_EMAIL, ORG_ID);

        for (int i = 0; i < warmupRequests; i++) {
            mockMvc.perform(get(STRATEGY_BASE_PATH + "/{id}/versions", strategy.getId())
                    .param("include_archived", "false")
                    .with(user(ANALYST_EMAIL).roles("ANALYST")))
                .andExpect(status().isOk());
        }

        List<Long> durations = new ArrayList<>();
        for (int i = 0; i < measuredRequests; i++) {
            long start = System.nanoTime();
            mockMvc.perform(get(STRATEGY_BASE_PATH + "/{id}/versions", strategy.getId())
                    .param("include_archived", "false")
                    .with(user(ANALYST_EMAIL).roles("ANALYST")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(versionsCount));
            durations.add(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        }

        long p95 = percentile(durations, 0.95d);
        long p50 = percentile(durations, 0.50d);

        long p95Budget = perfBudget(200L, 900L);
        long p50Budget = perfBudget(120L, 500L);

        System.out.printf(Locale.ROOT,
            "[TEST-09B] versions=%d warmup=%d runs=%d p50=%dms p95=%dms budgetP50=%dms budgetP95=%dms%n",
            versionsCount, warmupRequests, measuredRequests, p50, p95, p50Budget, p95Budget);

        assertThat(p95).isLessThanOrEqualTo(p95Budget);
        assertThat(p50).isLessThanOrEqualTo(p50Budget);
    }

    private void seedStrategies(int total, String orgId, String createdBy) {
        List<Strategy> batch = new ArrayList<>();
        for (int i = 0; i < total; i++) {
            Strategy strategy = new Strategy();
            strategy.setStatus(i % 2 == 0 ? "DRAFT" : "APPROVED");
            strategy.setVersion(1);
            strategy.setCreatedBy(createdBy);
            strategy.setOrgId(orgId);
            strategy.setInputText("Input de performance " + i + " con suficiente contenido para persistencia controlada.");
            strategy.setSystemType("web");
            strategy.setStack("react");
            strategy.setNfrs("[\"performance\",\"security\"]");
            strategy.setConstraints("[\"jwt-org-only\"]");
            strategy.setOutput("{\"scoring\":{\"coverage_pct\":85}} ");
            strategy.setCreatedAt(new Date(System.currentTimeMillis() - (long) i * 60000L));
            strategy.setUpdatedAt(new Date(System.currentTimeMillis() - (long) i * 1000L));
            strategy.setCoveragePct(85);
            batch.add(strategy);
        }
        strategyRepository.saveAll(batch);
    }

    private Strategy seedSingleStrategy(String orgId, String createdBy, String status) {
        Strategy strategy = new Strategy();
        strategy.setStatus(status);
        strategy.setVersion(versionsStartVersion());
        strategy.setCreatedBy(createdBy);
        strategy.setOrgId(orgId);
        strategy.setInputText("Input para medicion de versiones.");
        strategy.setSystemType("web");
        strategy.setStack("react");
        strategy.setNfrs("[\"performance\"]");
        strategy.setConstraints("[\"jwt-org-only\"]");
        strategy.setOutput("{\"scoring\":{\"coverage_pct\":82}} ");
        strategy.setCreatedAt(new Date());
        strategy.setUpdatedAt(new Date());
        strategy.setCoveragePct(82);
        return strategyRepository.save(strategy);
    }

    private void seedVersions(Long strategyId, int versionsCount, String orgId, String createdBy) {
        List<StrategyVersion> versions = new ArrayList<>();
        Date now = new Date();
        for (int version = 1; version <= versionsCount; version++) {
            StrategyVersion item = new StrategyVersion();
            item.setStrategyId(strategyId);
            item.setVersion(version);
            item.setStatus("DRAFT");
            item.setCreatedBy(createdBy);
            item.setOrgId(orgId);
            item.setInputText("Version " + version + " para test de performance.");
            item.setSystemType("web");
            item.setStack("react");
            item.setNfrs("[\"performance\"]");
            item.setConstraints("[\"jwt-org-only\"]");
            item.setOutput("{\"version\":" + version + "}");
            item.setCreatedAt(now);
            item.setUpdatedAt(now);
            item.setArchived(Boolean.FALSE);
            versions.add(item);
        }
        strategyVersionRepository.saveAll(versions);
    }

    private void stubSecurityContext(String email, String organizationId) {
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(buildAuthenticatedUser(email, organizationId));
    }

    private User buildAuthenticatedUser(String email, String organizationId) {
        Organization organization = Organization.builder()
            .id(organizationId)
            .name("Perf Org")
            .slug("perf-org")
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

    private long percentile(List<Long> values, double percentile) {
        List<Long> sorted = values.stream().sorted(Comparator.naturalOrder()).toList();
        int index = (int) Math.ceil(sorted.size() * percentile) - 1;
        return sorted.get(Math.max(index, 0));
    }

    private long perfBudget(long strictBudgetMs, long laptopBudgetMs) {
        return STRICT_PERF ? strictBudgetMs : laptopBudgetMs;
    }

    private int versionsStartVersion() {
        return 1;
    }
}
