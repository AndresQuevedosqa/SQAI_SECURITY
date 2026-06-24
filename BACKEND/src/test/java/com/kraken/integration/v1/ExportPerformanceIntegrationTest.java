package com.kraken.integration.v1;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.kraken.dto.requests.v1.ExportTestCasesRequestDTO;
import com.kraken.enums.Permission;
import com.kraken.models.ExportAuditLog;
import com.kraken.models.Organization;
import com.kraken.models.TestCase;
import com.kraken.models.TestCaseExport;
import com.kraken.repositories.ExportAuditLogRepository;
import com.kraken.repositories.TestCaseExportRepository;
import com.kraken.repositories.TestCaseRepository;
import com.kraken.services.v1.ExportService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ExportPerformanceIntegrationTest extends AbstractFeature06IntegrationTest {

    private static final boolean STRICT_PERF = Boolean.parseBoolean(
        System.getProperty("perf.strict", System.getenv().getOrDefault("CI", "false"))
    );

    @Autowired
    private ExportService exportService;

    @Autowired
    private TestCaseExportRepository testCaseExportRepository;

    @Autowired
    private ExportAuditLogRepository exportAuditLogRepository;

    @Autowired
    private TestCaseRepository testCaseRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @BeforeEach
    void tuneConcurrencyForPerformance() {
        ReflectionTestUtils.setField(exportService, "concurrency", 5);
        ReflectionTestUtils.setField(exportService, "timeoutPerCaseSeconds", 30);
    }

    @AfterEach
    void resetExportServiceTuning() {
        // Keep shared Spring context deterministic across integration classes.
        ReflectionTestUtils.setField(exportService, "concurrency", 1);
        ReflectionTestUtils.setField(exportService, "timeoutPerCaseSeconds", 30);
    }

    @Test
    void perf01_exportingTenCases_staysUnderFourSeconds() throws Exception {
        TestActor actor = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );
        var connection = createJiraConnection(actor, "qa", "perf01-secret");
        var libraryApplication = createLibraryApplication(actor);
        List<TestCase> cases = createCases(actor, libraryApplication, 10, "perf01");

        stubJiraHappyPathWithDelay(500);

        long durationMs = measureExport(actor.token(), connection.getId(), cases, "Sprint 42");

        assertThat(durationMs).isLessThan(perfBudget(4_000L, 6_000L));
    }

    @Test
    void perf02_exportingHundredCases_staysUnderSixtySeconds() throws Exception {
        TestActor actor = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );
        var connection = createJiraConnection(actor, "qa", "perf02-secret");
        var libraryApplication = createLibraryApplication(actor);
        List<TestCase> cases = createCases(actor, libraryApplication, 100, "perf02");

        stubJiraHappyPathWithDelay(500);

        long durationMs = measureExport(actor.token(), connection.getId(), cases, "Sprint 42");

        assertThat(durationMs).isLessThan(perfBudget(60_000L, 90_000L));
    }

    @Test
    void perf03_historyWithTenThousandRecords_hasP95UnderFiveHundredMilliseconds() throws Exception {
        TestActor actor = createActor(Permission.EXTERNAL_INTEGRATIONS_INDEX, Permission.QUALITY_REPORTS_INDEX);
        var connection = createJiraConnection(actor, "qa", "perf03-secret");
        var libraryApplication = createLibraryApplication(actor);
        var testCase = createReadyExportableCase(actor, libraryApplication, "perf03");

        seedExportHistory(actor.organization(), actor.user().getId(), connection, testCase, 10_000, "perf03-batch");

        for (int index = 0; index < (STRICT_PERF ? 5 : 3); index++) {
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/test-cases/export/history")
                    .param("page", "0")
                    .param("size", "20")
                    .header("Authorization", "Bearer " + actor.token()))
                .andExpect(status().isOk());
        }

        List<Long> durations = new ArrayList<>();
        for (int index = 0; index < (STRICT_PERF ? 20 : 12); index++) {
            long startedAt = System.nanoTime();
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/v1/test-cases/export/history")
                    .param("page", "0")
                    .param("size", "20")
                    .header("Authorization", "Bearer " + actor.token()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(20));
            durations.add(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt));
        }

        assertThat(p95(durations)).isLessThan(perfBudget(500L, 850L));
        assertThat(p50(durations)).isLessThan(perfBudget(200L, 400L));
    }

    @Test
    void perf04_tenConcurrentUsers_keepP95WithinTwentyPercentAndAvoid5xx() throws Exception {
        TestActor owner = createActor(
            Permission.EXTERNAL_INTEGRATIONS_INDEX,
            Permission.TEST_CASE_GENERATOR_PROCESS
        );
        Organization sharedOrg = owner.organization();
        var connection = createJiraConnection(owner, "qa", "perf04-secret");
        var libraryApplication = createLibraryApplication(owner);

        stubJiraHappyPathWithDelay(500);

        List<Long> baselineDurations = new ArrayList<>();
        int baselineRuns = STRICT_PERF ? 5 : 3;
        for (int index = 0; index < baselineRuns; index++) {
            List<TestCase> cases = createCases(owner, libraryApplication, 10, "perf04-baseline-" + index);
            baselineDurations.add(measureExport(owner.token(), connection.getId(), cases, "Sprint 42"));
        }
        long baselineP95 = p95(baselineDurations);

        List<TestActor> actors = new ArrayList<>();
        List<ExportScenario> scenarios = new ArrayList<>();
        int concurrentUsers = STRICT_PERF ? 10 : 8;
        for (int index = 0; index < concurrentUsers; index++) {
            TestActor actor = createActorInOrganization(sharedOrg,
                Permission.EXTERNAL_INTEGRATIONS_INDEX,
                Permission.TEST_CASE_GENERATOR_PROCESS);
            actors.add(actor);
            List<TestCase> cases = createCases(actor, libraryApplication, 10, "perf04-concurrent-" + index);
            scenarios.add(new ExportScenario(actor, cases));
        }

        ExecutorService executor = Executors.newFixedThreadPool(concurrentUsers);
        try {
            List<Future<MeasuredRequest>> futures = new ArrayList<>();
            for (ExportScenario scenario : scenarios) {
                futures.add(executor.submit(() -> performMeasuredExport(scenario.actor().token(), connection.getId(), scenario.cases(), "Sprint 42")));
            }

            List<Long> concurrentDurations = new ArrayList<>();
            for (Future<MeasuredRequest> future : futures) {
                MeasuredRequest measured = future.get();
                assertThat(measured.statusCode()).isEqualTo(200);
                concurrentDurations.add(measured.durationMs());
            }

            double factor = STRICT_PERF ? 1.20d : 2.50d; // 2.5x headroom for dev machines under concurrent load
            assertThat(p95(concurrentDurations)).isLessThanOrEqualTo((long) Math.ceil(baselineP95 * factor));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void perf05_findAllWithLatestExport_usesIndexedPlanAndHasP95UnderTwoHundredMilliseconds() {
        TestActor actor = createActor(Permission.EXTERNAL_INTEGRATIONS_INDEX);
        var connection = createJiraConnection(actor, "qa", "perf05-secret");
        var libraryApplication = createLibraryApplication(actor);

        List<TestCase> cases = createCases(actor, libraryApplication, 1_000, "perf05");
        List<TestCaseExport> exports = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (int index = 0; index < cases.size(); index++) {
            TestCase testCase = cases.get(index);
            String exportId = UUID.randomUUID().toString();

            exports.add(TestCaseExport.builder()
                .id(exportId)
                .testAutomationId(testCase.getTestAutomationId())
                .connection(connection)
                .externalId("SQAI-" + index)
                .externalUrl("https://jira.example.com/" + index)
                .exportStatus("EXPORTED")
                .exportDate(now.minusSeconds(index))
                .exportedBy(actor.user().getId())
                .organizationId(actor.organization().getId())
                .executionBatchId("perf05-batch-" + index)
                .sprintOrFolder("Sprint 42")
                .build());

            testCase.setLatestExportId(exportId);
        }

        testCaseExportRepository.saveAll(exports);
        testCaseRepository.saveAll(cases);

        for (int index = 0; index < 3; index++) {
            testCaseRepository.findAllWithLatestExport(actor.organization().getId(), PageRequest.of(0, 50));
        }

        List<Long> durations = new ArrayList<>();
        for (int index = 0; index < 10; index++) {
            long startedAt = System.nanoTime();
            var page = testCaseRepository.findAllWithLatestExport(actor.organization().getId(), PageRequest.of(0, 50));
            durations.add(TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt));
            assertThat(page.getContent()).hasSize(50);
        }

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> explainRows = jdbcTemplate.queryForList("""
            EXPLAIN
            select tc.*
            from test_cases tc
            left join test_case_exports tce on tc.latest_export_id = tce.id
            left join integration_connections ic on tce.connection_id = ic.id
            where tc.deleted_at is null
              and exists (
                  select 1
                  from user_organizations uo
                  where uo.user_id = tc.created_by
                    and uo.organization_id = ?
                    and uo.deleted_at is null
              )
            order by tc.updated_at desc
            """, actor.organization().getId());

        assertThat(explainRows)
            .extracting(row -> String.valueOf(row.get("type")))
            .doesNotContain("ALL");
        assertThat(p95(durations)).isLessThan(perfBudget(200L, 300L));
    }

    private long measureExport(String token, String connectionId, List<TestCase> cases, String sprintOrFolder) throws Exception {
        return performMeasuredExport(token, connectionId, cases, sprintOrFolder).durationMs();
    }

    private MeasuredRequest performMeasuredExport(String token, String connectionId, List<TestCase> cases, String sprintOrFolder) throws Exception {
        ExportTestCasesRequestDTO request = new ExportTestCasesRequestDTO();
        request.setConnectionId(connectionId);
        request.setSprintOrFolder(sprintOrFolder);
        request.setCases(cases.stream()
            .map(tc -> new ExportTestCasesRequestDTO.ExportCasePayloadDTO(
                String.valueOf(tc.getTestAutomationId()), "Test Case", "Test Description"))
            .toList());

        long startedAt = System.nanoTime();
        int statusCode = mockMvc.perform(authenticatedPost("/api/v1/test-cases/export", token, request))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getStatus();
        long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);

        return new MeasuredRequest(durationMs, statusCode);
    }

    private List<TestCase> createCases(TestActor actor,
                                       com.kraken.models.LibraryApplication libraryApplication,
                                       int count,
                                       String prefix) {
        List<TestCase> cases = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            cases.add(createReadyExportableCase(actor, libraryApplication, prefix + "-" + index));
        }
        return cases;
    }

    private void seedExportHistory(Organization organization,
                                   String userId,
                                   com.kraken.models.IntegrationConnection connection,
                                   TestCase testCase,
                                   int total,
                                   String batchPrefix) {
        List<TestCaseExport> chunk = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();

        for (int index = 0; index < total; index++) {
            chunk.add(TestCaseExport.builder()
                .testAutomationId(testCase.getTestAutomationId())
                .connection(connection)
                .externalId("EXT-" + index)
                .externalUrl("https://jira.example.com/browse/EXT-" + index)
                .exportStatus("EXPORTED")
                .exportDate(now.minusSeconds(index))
                .exportedBy(userId)
                .organizationId(organization.getId())
                .executionBatchId(batchPrefix + "-" + index)
                .sprintOrFolder("Sprint 42")
                .build());

            if (chunk.size() == 500) {
                testCaseExportRepository.saveAll(chunk);
                chunk.clear();
            }
        }

        if (!chunk.isEmpty()) {
            testCaseExportRepository.saveAll(chunk);
        }
    }

    private void stubJiraHappyPathWithDelay(int delayMs) {
        WIRE_MOCK.stubFor(get(urlPathEqualTo("/rest/agile/1.0/board"))
            .willReturn(aResponse()
                .withFixedDelay(delayMs)
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":1}]}")));
        WIRE_MOCK.stubFor(get(urlPathEqualTo("/rest/agile/1.0/board/1/sprint"))
            .willReturn(aResponse()
                .withFixedDelay(delayMs)
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"values\":[{\"id\":501,\"name\":\"Sprint 42\",\"state\":\"active\"}]}")));
        WIRE_MOCK.stubFor(post(urlPathEqualTo("/rest/api/3/issue"))
            .willReturn(aResponse()
                .withFixedDelay(delayMs)
                .withStatus(201)
                .withHeader("Content-Type", "application/json")
                .withBody("{\"key\":\"SQAI-123\",\"self\":\"https://jira.example.com/rest/api/3/issue/123\"}")));
    }

    private long p95(List<Long> values) {
        List<Long> sorted = values.stream().sorted(Comparator.naturalOrder()).toList();
        int index = (int) Math.ceil(sorted.size() * 0.95d) - 1;
        return sorted.get(Math.max(index, 0));
    }

    private long p50(List<Long> values) {
        List<Long> sorted = values.stream().sorted(Comparator.naturalOrder()).toList();
        int index = (int) Math.ceil(sorted.size() * 0.50d) - 1;
        return sorted.get(Math.max(index, 0));
    }

    private long perfBudget(long strictBudgetMs, long devBudgetMs) {
        return STRICT_PERF ? strictBudgetMs : devBudgetMs;
    }

    private record MeasuredRequest(long durationMs, int statusCode) {
    }

    private record ExportScenario(TestActor actor, List<TestCase> cases) {
    }
}