package com.kraken.services.v1.reporting;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.requests.v1.reporting.ReportingDashboardFilterRequestDTO;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.models.LibraryApplication;
import com.kraken.models.Organization;
import com.kraken.models.Role;
import com.kraken.models.TestAutomation;
import com.kraken.models.TestAutomationExecution;
import com.kraken.models.TestCaseRequest;
import com.kraken.models.TestType;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.repositories.LibraryApplicationRepository;
import com.kraken.repositories.OrganizationRepository;
import com.kraken.repositories.TestAutomationExecutionRepository;
import com.kraken.repositories.TestAutomationRepository;
import com.kraken.repositories.TestCaseRepository;
import com.kraken.repositories.TestCaseRequestRepository;
import com.kraken.repositories.TestCaseRepository.ReportingFunctionalTestCaseView;
import com.kraken.utilities.SecurityUtils;
import com.performance.scriptsPerformance.entity.PerformanceExecution;
import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.performance.scriptsPerformance.enums.ExecutionStatus;
import com.performance.scriptsPerformance.repository.PerformanceExecutionRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptRepository;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.RiskItem;
import com.sqai.strategies.repository.RiskAnalysisRepository;
import com.sqai.strategies.repository.RiskItemRepository;

@ExtendWith(MockitoExtension.class)
class ReportingDashboardServiceTest {

    private static final String ORG_ID = "00000000-0000-0000-0000-000000000001";
    private static final String APP_ID = "app-1";

    @Mock private SecurityUtils securityUtils;
    @Mock private OrganizationRepository organizationRepository;
    @Mock private LibraryApplicationRepository libraryApplicationRepository;
    @Mock private TestCaseRepository testCaseRepository;
    @Mock private TestCaseRequestRepository testCaseRequestRepository;
    @Mock private TestAutomationRepository testAutomationRepository;
    @Mock private TestAutomationExecutionRepository testAutomationExecutionRepository;
    @Mock private PerformanceExecutionRepository performanceExecutionRepository;
    @Mock private PerformanceScriptRepository performanceScriptRepository;
    @Mock private RiskAnalysisRepository riskAnalysisRepository;
    @Mock private RiskItemRepository riskItemRepository;

    private ReportingDashboardAccessService accessService;

    @InjectMocks private ReportingDashboardService reportingDashboardService;

    @BeforeEach
    void setUp() {
        accessService = new ReportingDashboardAccessService(
                securityUtils,
                organizationRepository,
                libraryApplicationRepository);
        reportingDashboardService = new ReportingDashboardService(
                accessService,
                testCaseRepository,
                testCaseRequestRepository,
                testAutomationRepository,
                testAutomationExecutionRepository,
                performanceExecutionRepository,
                performanceScriptRepository,
                riskAnalysisRepository,
                riskItemRepository,
                new ObjectMapper());

        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(buildUser("ANALYST"));
        when(organizationRepository.findById(ORG_ID)).thenReturn(Optional.of(Organization.builder()
                .id(ORG_ID)
                .active(1)
                .name("Org")
                .build()));
        when(libraryApplicationRepository.findLibraryApplicationIdsByOrganizationId(ORG_ID)).thenReturn(List.of(APP_ID));
    }

    @Test
    void functionalSection_calculatesTraditionalMetrics() {
        when(testCaseRequestRepository.findByLibraryApplicationIdInAndCreatedAtBetween(
                org.mockito.ArgumentMatchers.eq(List.of(APP_ID)),
                org.mockito.ArgumentMatchers.any(LocalDateTime.class),
                org.mockito.ArgumentMatchers.any(LocalDateTime.class)))
                .thenReturn(buildFunctionalRequests());
        when(testCaseRequestRepository.findTop5ByLibraryApplicationIdInAndCreatedAtBetweenOrderByCreatedAtDesc(
                org.mockito.ArgumentMatchers.eq(List.of(APP_ID)),
                org.mockito.ArgumentMatchers.any(LocalDateTime.class),
                org.mockito.ArgumentMatchers.any(LocalDateTime.class)))
                .thenReturn(buildFunctionalRequests().subList(0, 5));

        ReportingDashboardResponseDTO.FunctionalSection section = reportingDashboardService.getFunctionalSection(defaultFilters());

        assertEquals(10, section.totalCases());
        assertEquals(90.0, section.quality().percentage());
        assertEquals(88.0, section.effectiveness().percentage());
        assertEquals(80.0, section.coverage().percentage());
        assertEquals("TRADITIONAL", section.detectedFormat());
    }

        @Test
        void functionalSection_recentActivity_includesDiscardedAcceptanceAndReviewDuration() {
                when(testCaseRequestRepository.findByLibraryApplicationIdInAndCreatedAtBetween(
                                org.mockito.ArgumentMatchers.eq(List.of(APP_ID)),
                                org.mockito.ArgumentMatchers.any(LocalDateTime.class),
                                org.mockito.ArgumentMatchers.any(LocalDateTime.class)))
                                .thenReturn(buildFunctionalRequests());
                when(testCaseRequestRepository.findTop5ByLibraryApplicationIdInAndCreatedAtBetweenOrderByCreatedAtDesc(
                                org.mockito.ArgumentMatchers.eq(List.of(APP_ID)),
                                org.mockito.ArgumentMatchers.any(LocalDateTime.class),
                                org.mockito.ArgumentMatchers.any(LocalDateTime.class)))
                                .thenReturn(buildFunctionalRequests().subList(0, 5));

                ReportingDashboardResponseDTO.FunctionalSection section = reportingDashboardService.getFunctionalSection(defaultFilters());

                assertNotNull(section.recentActivity());
                assertTrue(section.recentActivity().size() > 0);

                ReportingDashboardResponseDTO.ActivityItem firstItem = section.recentActivity().get(0);
                assertNotNull(firstItem.discardedTestCases());
                assertEquals(1L, firstItem.discardedTestCases());
                assertNotNull(firstItem.acceptancePercentage());
                assertEquals(80.0, firstItem.acceptancePercentage());
                assertNotNull(firstItem.reviewDurationMinutes());
                assertEquals(50L, firstItem.reviewDurationMinutes());
                assertEquals("50:00", firstItem.reviewDuration());
        }

    @Test
    void dashboard_composesAutomationPerformanceAndSecurity() {
        when(testCaseRequestRepository.findByLibraryApplicationIdInAndCreatedAtBetween(
                org.mockito.ArgumentMatchers.eq(List.of(APP_ID)),
                org.mockito.ArgumentMatchers.any(LocalDateTime.class),
                org.mockito.ArgumentMatchers.any(LocalDateTime.class)))
                .thenReturn(buildFunctionalRequests());
        when(testCaseRequestRepository.findTop5ByLibraryApplicationIdInAndCreatedAtBetweenOrderByCreatedAtDesc(
                org.mockito.ArgumentMatchers.eq(List.of(APP_ID)),
                org.mockito.ArgumentMatchers.any(LocalDateTime.class),
                org.mockito.ArgumentMatchers.any(LocalDateTime.class)))
                .thenReturn(buildFunctionalRequests().subList(0, 5));
        when(testAutomationRepository.findByLibraryApplication_IdAndDeletedAtIsNull(APP_ID))
                .thenReturn(List.of(buildAutomation("automation-1"), buildAutomation("automation-2")));
        when(testAutomationExecutionRepository.findByTestAutomation_LibraryApplicationIdOrderByCreatedAtDesc(APP_ID))
                .thenReturn(buildExecutions());
        when(performanceExecutionRepository.findByOrganizationIdOrderByStartedAtDesc(ORG_ID, org.springframework.data.domain.PageRequest.of(0, 250)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(buildPerformanceExecutions()));
        when(performanceScriptRepository.findActiveScriptsByOrganizationId(ORG_ID, org.springframework.data.domain.PageRequest.of(0, Integer.MAX_VALUE)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of()));
        when(riskAnalysisRepository.findByOrgId(1L, org.springframework.data.domain.PageRequest.of(0, 250)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(buildRiskAnalysis())));
        when(riskItemRepository.findByAnalysisId(99L)).thenReturn(buildRiskItems());

        ReportingDashboardResponseDTO response = reportingDashboardService.getDashboard(defaultFilters());

        assertNotNull(response);
        assertEquals(0, response.automation().webScripts());
        assertEquals(2, response.automation().apiScripts());
        assertEquals(15, response.automation().totalExecutions());
        assertEquals(0, response.automation().webExecutions());
        assertEquals(15, response.automation().apiExecutions());
        assertEquals(80.0, response.automation().successRate());
                assertEquals(80.0, response.automation().successfulPercentage());
                assertEquals(20.0, response.automation().failedPercentage());
        assertEquals(3, response.consolidated().automationFailedExecutions());
        assertEquals(20.0, response.consolidated().automationFailedRate());
        assertEquals(3, response.performance().totalReports());
        assertEquals(5, response.security().totalVulnerabilities());
        assertEquals(2, response.security().criticalOpen());
        assertEquals(90.0, response.consolidated().functionalQuality());
    }

    @Test
    void automationSection_doesNotCountRunningAsFailed() {
        when(testAutomationRepository.findByLibraryApplication_IdAndDeletedAtIsNull(APP_ID))
                .thenReturn(List.of(buildAutomation("automation-1"), buildAutomation("automation-2")));
        when(testAutomationExecutionRepository.findByTestAutomation_LibraryApplicationIdOrderByCreatedAtDesc(APP_ID))
                .thenReturn(List.of(
                        TestAutomationExecution.builder()
                                .id("exec-passed")
                                .createdAt(LocalDateTime.now().minusMinutes(1))
                                .status(TestAutomationExecution.ExecutionStatus.PASSED)
                                .testAutomation(buildAutomation("automation-1"))
                                .build(),
                        TestAutomationExecution.builder()
                                .id("exec-running")
                                .createdAt(LocalDateTime.now())
                                .status(TestAutomationExecution.ExecutionStatus.RUNNING)
                                .testAutomation(buildAutomation("automation-2"))
                                .build()));

        ReportingDashboardResponseDTO.AutomationSection section = reportingDashboardService.getAutomationSection(defaultFilters());

        assertEquals(2, section.totalExecutions());
        assertEquals(1, section.successfulExecutions());
        assertEquals(0, section.failedExecutions());
        assertEquals(50.0, section.successfulPercentage());
        assertEquals(0.0, section.failedPercentage());
    }

    @Test
    void automationSection_filtersScriptsByDateRange() {
        TestAutomation inRange = buildAutomationWithCreatedAt("automation-in-range", LocalDateTime.now().minusDays(1));
        TestAutomation outOfRange = buildAutomationWithCreatedAt("automation-old", LocalDateTime.now().minusDays(25));

        when(testAutomationRepository.findByLibraryApplication_IdAndDeletedAtIsNull(APP_ID))
                .thenReturn(List.of(inRange, outOfRange));
        when(testAutomationExecutionRepository.findByTestAutomation_LibraryApplicationIdOrderByCreatedAtDesc(APP_ID))
                .thenReturn(List.of());

        ReportingDashboardResponseDTO.AutomationSection section = reportingDashboardService.getAutomationSection(defaultFilters());

        assertEquals(1, section.totalScripts());
    }

    @Test
    void performanceSection_filtersScriptsByDateAndType() {
        ReportingDashboardFilterRequestDTO filters = defaultFilters();
        filters.setScriptType("POSTMAN");

        PerformanceExecution inRangeExecution = PerformanceExecution.builder()
                .id("perf-in")
                .scriptId("script-postman")
                .organizationId(ORG_ID)
                .status(ExecutionStatus.COMPLETADA)
                .executionStartedAt(LocalDateTime.now().minusDays(1))
                .avgResponseTimeMs(100L)
                .totalErrors(0L)
                .build();

        PerformanceExecution outByScriptTypeExecution = PerformanceExecution.builder()
                .id("perf-out-type")
                .scriptId("script-swagger")
                .organizationId(ORG_ID)
                .status(ExecutionStatus.COMPLETADA)
                .executionStartedAt(LocalDateTime.now().minusDays(1))
                .avgResponseTimeMs(200L)
                .totalErrors(1L)
                .build();

        when(performanceExecutionRepository.findByOrganizationIdOrderByStartedAtDesc(ORG_ID, org.springframework.data.domain.PageRequest.of(0, 250)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(inRangeExecution, outByScriptTypeExecution)));

        PerformanceScript postmanScript = PerformanceScript.builder()
                .id("script-postman")
                .organizationId(ORG_ID)
                .scriptType("POSTMAN")
                .createdAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .build();

        PerformanceScript swaggerScript = PerformanceScript.builder()
                .id("script-swagger")
                .organizationId(ORG_ID)
                .scriptType("SWAGGER")
                .createdAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now().minusDays(1))
                .build();

        when(performanceScriptRepository.findActiveScriptsByOrganizationId(ORG_ID, org.springframework.data.domain.PageRequest.of(0, Integer.MAX_VALUE)))
                .thenReturn(new org.springframework.data.domain.PageImpl<>(List.of(postmanScript, swaggerScript)));

        ReportingDashboardResponseDTO.PerformanceSection section = reportingDashboardService.getPerformanceSection(filters);

        assertEquals(1, section.totalScripts());
        assertEquals(1, section.postmanScripts());
        assertEquals(0, section.swaggerScripts());
        assertEquals(1, section.totalReports());
    }

    private ReportingDashboardFilterRequestDTO defaultFilters() {
        ReportingDashboardFilterRequestDTO filters = new ReportingDashboardFilterRequestDTO();
                filters.setDateFrom(LocalDate.now().minusDays(5));
        filters.setDateTo(LocalDate.now().plusDays(1));
        return filters;
    }

        private List<ReportingFunctionalTestCaseView> buildTraditionalCases() {
                List<ReportingFunctionalTestCaseView> cases = new java.util.ArrayList<>();
        TestType type = TestType.builder().id(1L).name("Functional").slug("functional").build();
        for (int index = 0; index < 30; index++) {
            boolean valid = index < 27;
            boolean effectivenessEligible = index < 25;
            boolean approved = index < 20;
            boolean executed = index < 24;
            String attributes = valid
                    ? "{\"title\":\"Case " + index + "\",\"description\":\"desc\",\"expected_result\":\"ok\",\"effectivenessEligible\":" + effectivenessEligible + "}"
                    : "{\"title\":\"Case " + index + "\",\"effectivenessEligible\":" + effectivenessEligible + "}";
                        String randomId = "tc-" + index;
                        String steps = "[]";
                        LocalDateTime executedAt = executed ? LocalDateTime.now().minusHours(index) : null;
                        LocalDateTime createdAt = LocalDateTime.now().minusHours(index + 1);
                        LocalDateTime updatedAt = LocalDateTime.now().minusHours(index);
                        cases.add(new ReportingFunctionalTestCaseView() {
                                @Override
                                public String getRandomId() {
                                        return randomId;
                                }

                                @Override
                                public String getAttributes() {
                                        return attributes;
                                }

                                @Override
                                public String getSteps() {
                                        return steps;
                                }

                                @Override
                                public Boolean getApproved() {
                                        return approved;
                                }

                                @Override
                                public Boolean getReady() {
                                        return effectivenessEligible;
                                }

                                @Override
                                public LocalDateTime getExecutedAt() {
                                        return executedAt;
                                }

                                @Override
                                public LocalDateTime getUpdatedAt() {
                                        return updatedAt;
                                }

                                @Override
                                public LocalDateTime getCreatedAt() {
                                        return createdAt;
                                }

                                @Override
                                public Long getTestTypeId() {
                                        return type.getId();
                                }

                                @Override
                                public String getTestTypeName() {
                                        return type.getName();
                                }

                                @Override
                                public String getTestTypeSlug() {
                                        return type.getSlug();
                                }
                        });
        }
        return cases;
    }

        private List<TestCaseRequest> buildFunctionalRequests() {
                List<TestCaseRequest> requests = new java.util.ArrayList<>();
                for (int index = 0; index < 10; index++) {
                                LocalDateTime createdAt = LocalDateTime.now().minusHours(index + 1);
                                LocalDateTime reviewEndDate = createdAt.plusMinutes(50);
                        requests.add(TestCaseRequest.builder()
                                        .id((long) index + 1)
                                        .requestId("req-" + index)
                                        .createdBy("user-1")
                                        .libraryApplicationId(APP_ID)
                                        .testCasesCount(10)
                                        .acceptedTestCases(8)
                                        .modifiedTestCases(1)
                                        .discardedTestCases(1)
                                        .inputUser("Input " + index)
                                        .output("{\"coverage\":80,\"test_cases\":[{\"status\":\"accepted\"}]}")
                                        .createdAt(createdAt)
                                        .reviewEndDate(reviewEndDate)
                                        .updatedAt(LocalDateTime.now().minusHours(index))
                                        .user(buildUser("ANALYST"))
                                        .build());
                }
                return requests;
        }

    private TestAutomation buildAutomation(String id) {
        return TestAutomation.builder()
                .id(id)
                .name(id)
                .title(id)
                .type(TestAutomation.TestAutomationType.API)
                .libraryApplication(LibraryApplication.builder().id(APP_ID).organizationId(ORG_ID).name("App").build())
                .createdAt(LocalDateTime.now().minusDays(1))
                .updatedAt(LocalDateTime.now())
                .build();
    }

        private TestAutomation buildAutomationWithCreatedAt(String id, LocalDateTime createdAt) {
                return TestAutomation.builder()
                                .id(id)
                                .name(id)
                                .title(id)
                                .type(TestAutomation.TestAutomationType.API)
                                .libraryApplication(LibraryApplication.builder().id(APP_ID).organizationId(ORG_ID).name("App").build())
                                .createdAt(createdAt)
                                .updatedAt(createdAt)
                                .build();
        }

    private List<TestAutomationExecution> buildExecutions() {
        List<TestAutomationExecution> executions = new java.util.ArrayList<>();
        for (int index = 0; index < 15; index++) {
            executions.add(TestAutomationExecution.builder()
                    .id("exec-" + index)
                    .createdAt(LocalDateTime.now().minusDays(index % 3))
                    .status(index < 12 ? TestAutomationExecution.ExecutionStatus.PASSED : TestAutomationExecution.ExecutionStatus.FAILED)
                    .testAutomation(buildAutomation("automation-" + index))
                    .build());
        }
        return executions;
    }

    private List<PerformanceExecution> buildPerformanceExecutions() {
        return List.of(
                PerformanceExecution.builder().id("perf-1").label("22 abr").organizationId(ORG_ID)
                        .status(ExecutionStatus.COMPLETADA).executionStartedAt(LocalDateTime.now().minusDays(1))
                        .avgResponseTimeMs(120L).totalErrors(0L).build(),
                PerformanceExecution.builder().id("perf-2").label("14 abr").organizationId(ORG_ID)
                        .status(ExecutionStatus.COMPLETADA).executionStartedAt(LocalDateTime.now().minusDays(2))
                        .avgResponseTimeMs(150L).totalErrors(1L).build(),
                PerformanceExecution.builder().id("perf-3").label("5 abr").organizationId(ORG_ID)
                        .status(ExecutionStatus.COMPLETADA).executionStartedAt(LocalDateTime.now().minusDays(3))
                        .avgResponseTimeMs(180L).totalErrors(0L).build());
    }

    private RiskAnalysis buildRiskAnalysis() {
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setId(99L);
        analysis.setOrgId(1L);
        analysis.setCreatedAt(LocalDateTime.now());
        analysis.setGlobalScore(75);
        return analysis;
    }

    private List<RiskItem> buildRiskItems() {
        return List.of(
                riskItem(1L, "Item 1", "CRITICAL", "OPEN"),
                riskItem(2L, "Item 2", "CRITICAL", "OPEN"),
                riskItem(3L, "Item 3", "MEDIUM", "OPEN"),
                riskItem(4L, "Item 4", "LOW", "OPEN"),
                riskItem(5L, "Item 5", "INFO", "CLOSED"));
    }

    private RiskItem riskItem(Long id, String name, String level, String status) {
        RiskItem item = new RiskItem();
        item.setId(id);
        item.setAnalysisId(99L);
        item.setName(name);
        item.setLevel(level);
        item.setStatus(status);
        item.setUpdatedAt(LocalDateTime.now().minusHours(id));
        return item;
    }

    private User buildUser(String roleName) {
        Organization org = Organization.builder().id(ORG_ID).name("Org").slug("org").active(1).build();
        Role role = Role.builder()
                .name(roleName)
                .permissions(Set.of(
                        com.kraken.models.Permission.builder().code(Permission.REPORTING_DASHBOARD_FUNCTIONAL.name()).build(),
                        com.kraken.models.Permission.builder().code(Permission.REPORTING_DASHBOARD_AUTOMATION.name()).build(),
                        com.kraken.models.Permission.builder().code(Permission.REPORTING_DASHBOARD_PERFORMANCE.name()).build(),
                        com.kraken.models.Permission.builder().code(Permission.REPORTING_DASHBOARD_SECURITY.name()).build(),
                        com.kraken.models.Permission.builder().code(Permission.REPORTING_DASHBOARD_CONSOLIDATED.name()).build()))
                .build();
        User user = User.builder().id("user-1").username("user").email("user@example.com").password("x").roles(Set.of(role)).build();
        UserOrganization relation = UserOrganization.builder().user(user).organization(org).isDefault(true).build();
        user.setOrganizations(Set.of(relation));
        return user;
    }
}