package com.kraken.services.v1.reporting;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.TextStyle;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.requests.v1.reporting.ReportingDashboardFilterRequestDTO;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.ActivityItem;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.AppliedFilters;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.AutomationExecutionItem;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.AutomationHistoryBucket;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.AutomationSection;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.AutomationTypeBreakdown;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.ConsolidatedSection;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.CoverageScenario;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.FunctionalSection;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.MetricBreakdown;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.PerformanceReportItem;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.PerformanceSection;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.SectionIssue;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.SectionState;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.SecurityPriorityItem;
import com.kraken.dto.responses.v1.reporting.ReportingDashboardResponseDTO.SecuritySection;
import com.kraken.enums.Permission;
import com.kraken.models.TestAutomation;
import com.kraken.models.TestAutomationExecution;
import com.kraken.models.TestCaseRequest;
import com.kraken.repositories.TestCaseRepository.ReportingFunctionalTestCaseView;
import com.kraken.repositories.TestAutomationExecutionRepository;
import com.kraken.repositories.TestAutomationExecutionRepository.AutomationExecutionSummary;
import com.kraken.repositories.TestAutomationRepository;
import com.kraken.repositories.TestCaseRepository;
import com.kraken.repositories.TestCaseRequestRepository;
import com.performance.scriptsPerformance.entity.PerformanceExecution;
import com.performance.scriptsPerformance.repository.PerformanceExecutionRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptRepository;
import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.RiskItem;
import com.sqai.strategies.repository.RiskAnalysisRepository;
import com.sqai.strategies.repository.RiskItemRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ReportingDashboardService {

    private static final Pattern GHERKIN_KEYWORD = Pattern.compile("(?i)\\b(feature|scenario|given|when|then)\\b");

    private final ReportingDashboardAccessService accessService;
    private final TestCaseRepository testCaseRepository;
    private final TestCaseRequestRepository testCaseRequestRepository;
    private final TestAutomationRepository testAutomationRepository;
    private final TestAutomationExecutionRepository testAutomationExecutionRepository;
    private final PerformanceExecutionRepository performanceExecutionRepository;
    private final PerformanceScriptRepository performanceScriptRepository;
    private final RiskAnalysisRepository riskAnalysisRepository;
    private final RiskItemRepository riskItemRepository;
    private final ObjectMapper objectMapper;

    public ReportingDashboardResponseDTO getDashboard(ReportingDashboardFilterRequestDTO filters) {
        ReportingDashboardAccessService.ReportingAccessContext context = accessService.resolve(filters);

        List<SectionIssue> issues = new ArrayList<>();
        FunctionalSection functional = capture("functional", issues, () -> buildFunctionalSection(context));
        AutomationSection automation = capture("automation", issues, () -> buildAutomationSection(context));
        PerformanceSection performance = capture("performance", issues, () -> buildPerformanceSection(context));
        SecuritySection security = capture("security", issues, () -> buildSecuritySection(context));
        ConsolidatedSection consolidated = buildConsolidatedSection(functional, automation, performance, security);

        return new ReportingDashboardResponseDTO(
                toAppliedFilters(context),
                consolidated,
                functional,
                automation,
                performance,
                security,
                List.copyOf(issues));
    }

    public FunctionalSection getFunctionalSection(ReportingDashboardFilterRequestDTO filters) {
        ReportingDashboardAccessService.ReportingAccessContext context = accessService.resolve(filters);
        ensureSectionAccess(context, Permission.REPORTING_DASHBOARD_FUNCTIONAL, "funcional");
        return buildFunctionalSection(context);
    }

    public AutomationSection getAutomationSection(ReportingDashboardFilterRequestDTO filters) {
        ReportingDashboardAccessService.ReportingAccessContext context = accessService.resolve(filters);
        ensureSectionAccess(context, Permission.REPORTING_DASHBOARD_AUTOMATION, "automatización");
        return buildAutomationSection(context);
    }

    public PerformanceSection getPerformanceSection(ReportingDashboardFilterRequestDTO filters) {
        ReportingDashboardAccessService.ReportingAccessContext context = accessService.resolve(filters);
        ensureSectionAccess(context, Permission.REPORTING_DASHBOARD_PERFORMANCE, "performance");
        return buildPerformanceSection(context);
    }

    public SecuritySection getSecuritySection(ReportingDashboardFilterRequestDTO filters) {
        ReportingDashboardAccessService.ReportingAccessContext context = accessService.resolve(filters);
        ensureSectionAccess(context, Permission.REPORTING_DASHBOARD_SECURITY, "seguridad");
        return buildSecuritySection(context);
    }

    public ConsolidatedSection getConsolidatedSection(ReportingDashboardFilterRequestDTO filters) {
        ReportingDashboardAccessService.ReportingAccessContext context = accessService.resolve(filters);
        ensureSectionAccess(context, Permission.REPORTING_DASHBOARD_CONSOLIDATED, "consolidado");
        return buildConsolidatedSection(
                buildFunctionalSection(context),
                buildAutomationSection(context),
                buildPerformanceSection(context),
                buildSecuritySection(context));
    }

    public List<ActivityItem> getFunctionalRecentActivity(ReportingDashboardFilterRequestDTO filters) {
        return getFunctionalSection(filters).recentActivity();
    }

        public ReportingDashboardResponseDTO.FunctionalCoverageDetail getFunctionalCoverage(ReportingDashboardFilterRequestDTO filters) {
        ReportingDashboardAccessService.ReportingAccessContext context = accessService.resolve(filters);
        List<TestCaseRequest> requests = filterTestCaseRequests(context);
        if (requests.isEmpty()) {
            return null;
        }
        TestCaseRequest latest = requests.stream()
            .sorted(Comparator.comparing(TestCaseRequest::getCreatedAt).reversed())
            .filter(request -> hasCoverageData(readJson(request.getOutput())))
            .findFirst()
            .orElseGet(() -> requests.stream()
                .max(Comparator.comparing(TestCaseRequest::getCreatedAt))
                .orElse(null));
        if (latest == null) {
            return null;
        }
        JsonNode outputNode = readJson(latest.getOutput());
        JsonNode detail = extractCoverageDetail(outputNode);
        List<ReportingDashboardResponseDTO.CoverageScenario> scenarios = extractScenarios(outputNode);
        return new ReportingDashboardResponseDTO.FunctionalCoverageDetail(
            latest.getId(),
            latest.getCreatedAt(),
            detail,
            scenarios);
        }

    public List<AutomationHistoryBucket> getAutomationHistory(ReportingDashboardFilterRequestDTO filters) {
        return getAutomationSection(filters).history();
    }

        public List<AutomationExecutionItem> getAutomationExecutions(ReportingDashboardFilterRequestDTO filters, String status) {
        ReportingDashboardAccessService.ReportingAccessContext context = accessService.resolve(filters);
            ensureSectionAccess(context, Permission.REPORTING_DASHBOARD_AUTOMATION, "automatización");
        AutomationOutcome outcome = parseAutomationOutcome(status);

        return filterAutomationExecutions(context).stream()
            .filter(execution -> matchesAutomationOutcome(execution.getStatus(), outcome))
            .sorted(Comparator.comparing(AutomationExecutionSummary::getCreatedAt).reversed())
            .map(execution -> new AutomationExecutionItem(
                execution.getId(),
                execution.getAutomationId(),
                execution.getAutomationName() != null ? execution.getAutomationName() : execution.getId(),
                resolveExecutionCreator(execution),
                execution.getAutomationType() != null ? execution.getAutomationType().name() : null,
                execution.getCreatedAt(),
                normalizeAutomationExecutionStatus(execution.getStatus())))
            .toList();
        }

    public List<PerformanceReportItem> getPerformanceRecentReports(ReportingDashboardFilterRequestDTO filters) {
        return getPerformanceSection(filters).recentReports();
    }

    public List<SecurityPriorityItem> getSecurityPriorities(ReportingDashboardFilterRequestDTO filters) {
        return getSecuritySection(filters).prioritizedItems();
    }

    private FunctionalSection buildFunctionalSection(ReportingDashboardAccessService.ReportingAccessContext context) {
        ensureSectionAccess(context, Permission.REPORTING_DASHBOARD_FUNCTIONAL, "funcional");
        List<TestCaseRequest> requests = filterTestCaseRequests(context);
        if (requests.isEmpty()) {
            return new FunctionalSection(SectionState.NO_DATA, "Sin datos", "N/A", 0,
                emptyMetric(), emptyMetric(), emptyMetric(), List.of());
        }

        // Total de casos de prueba en el rango de fechas seleccionado
        long totalCases = requests.size();
        
        // Efectividad: proporción de casos aceptados sobre el total de casos revisados (generados - descartados)
        long totalReviewed = requests.stream()
            .mapToLong(request -> {
                long generated = Math.max(0, request.getTestCasesCount());
                long discarded = Math.max(0, request.getDiscardedTestCases());
                return Math.max(0, generated - discarded);
            })
            .sum();
        long acceptedCases = requests.stream().mapToLong(request -> Math.max(0, request.getAcceptedTestCases())).sum();
        long acceptedCasesBounded = Math.min(acceptedCases, totalReviewed);

        long totalGeneratedCases = requests.stream()
                .mapToLong(request -> Math.max(0, request.getTestCasesCount()))
                .sum();
        long modifiedCases = requests.stream()
                .mapToLong(request -> Math.max(0, request.getModifiedTestCases()))
                .sum();
        long modifiedCasesBounded = Math.min(modifiedCases, totalGeneratedCases);
        long nonModifiedCases = Math.max(0, totalGeneratedCases - modifiedCasesBounded);

        // Fórmulas alineadas con el módulo de reportes (calidad = no modificados / generados)
        double effectiveness = (totalReviewed > 0) ? (double) acceptedCasesBounded / totalReviewed * 100 : 0;
        double quality = (totalGeneratedCases > 0) ? (double) nonModifiedCases / totalGeneratedCases * 100 : 0;

        Optional<Double> lastCoverage = requests.stream()
            .sorted(Comparator.comparing(TestCaseRequest::getCreatedAt).reversed())
            .map(this::extractCoveragePercentage)
            .filter(Objects::nonNull)
            .findFirst();

        List<ActivityItem> recentActivity = buildFunctionalRecentActivity(context);
        String detectedFormat = resolveDetectedFormatFromRequests(requests);

        return new FunctionalSection(
            SectionState.READY,
            null,
            detectedFormat,
            totalCases,
            metric((long) quality, 100),
            metric((long) effectiveness, 100),
            lastCoverage.isEmpty() ? emptyMetric() : metric((long) Math.round(lastCoverage.get()), 100),
            recentActivity);
        }

    private AutomationSection buildAutomationSection(ReportingDashboardAccessService.ReportingAccessContext context) {
        ensureSectionAccess(context, Permission.REPORTING_DASHBOARD_AUTOMATION, "automatización");
        // totalScripts = automatizaciones creadas/actualizadas en el rango seleccionado
        List<TestAutomation> allScripts = filterAutomations(context);
        // Fix performance: proyección sin LOBs (no carga report/logs LONGTEXT ~148MB).
        List<AutomationExecutionSummary> executions = filterAutomationExecutions(context);

        if (allScripts.isEmpty() && executions.isEmpty()) {
            return new AutomationSection(SectionState.NO_DATA, "Sin datos", 0, 0, 0, 0, 0, 0, 0, 0,
                    0D, 0D, 0D,
                    new AutomationTypeBreakdown(0, 0, 0, 0, 0, 0),
                    List.<AutomationHistoryBucket>of(),
                    List.<ActivityItem>of());
        }

        long successful = executions.stream()
                .filter(e -> isSuccessfulStatus(e.getStatus()))
                .count();
        long failed = executions.stream()
                .filter(e -> isFailedStatus(e.getStatus()))
                .count();

        // Desglose de scripts por tipo
        long webScripts = allScripts.stream()
                .filter(a -> a.getType() == TestAutomation.TestAutomationType.WEB).count();
        long apiScripts = allScripts.stream()
                .filter(a -> a.getType() == TestAutomation.TestAutomationType.API).count();
        long mixedScripts = allScripts.stream()
                .filter(a -> a.getType() == TestAutomation.TestAutomationType.MIXED).count();

        // Desglose de ejecuciones por tipo de automation
        long webExecutions = executions.stream()
                .filter(e -> e.getAutomationType() == TestAutomation.TestAutomationType.WEB)
                .count();
        long apiExecutions = executions.stream()
                .filter(e -> e.getAutomationType() == TestAutomation.TestAutomationType.API)
                .count();
        long mixedExecutions = executions.stream()
                .filter(e -> e.getAutomationType() == TestAutomation.TestAutomationType.MIXED)
                .count();

        AutomationTypeBreakdown typeBreakdown = new AutomationTypeBreakdown(
                webScripts, apiScripts, mixedScripts,
                webExecutions, apiExecutions, mixedExecutions);

        Map<YearMonth, List<AutomationExecutionSummary>> grouped = executions.stream()
                .collect(Collectors.groupingBy(execution -> YearMonth.from(execution.getCreatedAt()), LinkedHashMap::new,
                        Collectors.toList()));

        List<AutomationHistoryBucket> history = grouped.entrySet().stream()
                .sorted(Map.Entry.<YearMonth, List<AutomationExecutionSummary>>comparingByKey().reversed())
                .map(entry -> {
                    long bucketSuccessful = entry.getValue().stream()
                            .filter(e -> isSuccessfulStatus(e.getStatus()))
                            .count();
                    long bucketFailed = entry.getValue().stream()
                            .filter(e -> isFailedStatus(e.getStatus()))
                            .count();
                    return new AutomationHistoryBucket(
                            formatBucket(entry.getKey()),
                            entry.getValue().size(),
                            bucketSuccessful,
                            bucketFailed);
                })
                .toList();

        List<ActivityItem> recentActivity = executions.stream()
                .sorted(Comparator.comparing(AutomationExecutionSummary::getCreatedAt).reversed())
                .limit(5)
                .map(execution -> new ActivityItem(
                        execution.getId(),
                        execution.getAutomationName() != null ? execution.getAutomationName() : execution.getId(),
                        execution.getAutomationType() != null ? execution.getAutomationType().name() : null,
                        execution.getCreatedAt(),
                        translateExecutionStatus(execution.getStatus()),
                        null,
                        null,
                    null,
                        null))
                .toList();

        return new AutomationSection(
                SectionState.READY,
                null,
                allScripts.size(),
                webScripts,
                apiScripts,
                executions.size(),
                webExecutions,
                apiExecutions,
                successful,
                failed,
                percentage(successful, executions.size()),
                percentage(failed, executions.size()),
                percentage(successful, executions.size()),
                typeBreakdown,
                history,
                recentActivity);
    }

    private PerformanceSection buildPerformanceSection(ReportingDashboardAccessService.ReportingAccessContext context) {
        ensureSectionAccess(context, Permission.REPORTING_DASHBOARD_PERFORMANCE, "performance");

        List<com.performance.scriptsPerformance.entity.PerformanceScript> allScripts = 
            performanceScriptRepository.findActiveScriptsByOrganizationId(context.organizationId(), PageRequest.of(0, Integer.MAX_VALUE))
            .getContent()
            .stream()
            .filter(script -> between(resolvePerformanceScriptDate(script), context.dateFrom(), context.dateTo()))
            .filter(script -> matchesPerformanceScriptType(script, context.scriptType()))
            .toList();

        Map<String, PerformanceScript> scriptsById = allScripts.stream()
            .collect(Collectors.toMap(PerformanceScript::getId, script -> script, (left, right) -> left));

        List<PerformanceExecution> executions = performanceExecutionRepository
                .findByOrganizationIdOrderByStartedAtDesc(context.organizationId(), PageRequest.of(0, 250))
                .stream()
                .filter(execution -> between(resolvePerformanceDate(execution), context.dateFrom(), context.dateTo()))
            .filter(execution -> execution.getScriptId() == null || scriptsById.containsKey(execution.getScriptId()))
                .toList();
        
        long totalScripts = allScripts.size();
        long postmanScripts = allScripts.stream()
                .filter(s -> "POSTMAN".equalsIgnoreCase(s.getScriptType()))
                .count();
        long swaggerScripts = allScripts.stream()
                .filter(s -> "SWAGGER".equalsIgnoreCase(s.getScriptType()))
                .count();
        long apiScripts = allScripts.stream()
                .filter(s -> "API".equalsIgnoreCase(s.getScriptType()))
                .count();

        if (executions.isEmpty()) {
            return new PerformanceSection(SectionState.NO_DATA, "Sin datos", 0, null, 
                    (int) totalScripts, (int) postmanScripts, (int) swaggerScripts, (int) apiScripts,
                    LocalDateTime.now(), List.of());
        }

        double averageResponseTime = executions.stream()
                .map(PerformanceExecution::getAvgResponseTimeMs)
                .filter(value -> value != null)
                .mapToLong(Long::longValue)
                .average()
                .orElse(0);

        List<PerformanceReportItem> reports = executions.stream()
                .sorted(Comparator.comparing(this::resolvePerformanceDate).reversed())
                .limit(5)
                .map(execution -> new PerformanceReportItem(
                        execution.getId(),
                        execution.getLabel() != null ? execution.getLabel() : execution.getScriptId(),
                        resolvePerformanceDate(execution),
                        execution.getStatus() != null ? execution.getStatus().name() : null,
                        execution.getAvgResponseTimeMs(),
                        execution.getTotalErrors()))
                .toList();

        return new PerformanceSection(
                SectionState.READY,
                null,
                executions.size(),
                Math.round(averageResponseTime * 100.0) / 100.0,
                (int) totalScripts,
                (int) postmanScripts,
                (int) swaggerScripts,
                (int) apiScripts,
                LocalDateTime.now(),
                reports);
    }

    private SecuritySection buildSecuritySection(ReportingDashboardAccessService.ReportingAccessContext context) {
        ensureSectionAccess(context, Permission.REPORTING_DASHBOARD_SECURITY, "seguridad");
        Optional<Long> riskOrgId = resolveRiskOrgId(context.organizationId());
        if (riskOrgId.isEmpty()) {
            return new SecuritySection(SectionState.NO_DATA, "Sin datos", null, null, 0, 0, 0, 0, List.of(), List.of());
        }

        List<RiskAnalysis> analyses = riskAnalysisRepository.findByOrgId(riskOrgId.get(), PageRequest.of(0, 250))
                .stream()
                .filter(analysis -> between(analysis.getCreatedAt(), context.dateFrom(), context.dateTo()))
                .toList();

        if (analyses.isEmpty()) {
            return new SecuritySection(SectionState.NO_DATA, "Sin datos", null, null, 0, 0, 0, 0, List.of(), List.of());
        }

        List<RiskItem> items = analyses.stream()
                .map(RiskAnalysis::getId)
                .map(riskItemRepository::findByAnalysisId)
                .flatMap(Collection::stream)
                .toList();

        if (items.isEmpty()) {
            return new SecuritySection(SectionState.NO_DATA, "Sin datos", null, null, 0, 0, 0, 0, List.of(), List.of());
        }

        long total = items.size();
        long criticalOpen = items.stream()
                .filter(item -> "CRITICAL".equalsIgnoreCase(item.getLevel()))
                .filter(item -> isOpenStatus(item.getStatus()))
                .count();
        long openCount = items.stream().filter(item -> isOpenStatus(item.getStatus())).count();
        long closedCount = items.stream().filter(item -> !isOpenStatus(item.getStatus())).count();

        List<SecurityPriorityItem> prioritizedItems = items.stream()
                .map(item -> new SecurityPriorityItem(
                        item.getId(),
                        item.getName(),
                        item.getLevel(),
                        item.getStatus(),
                        scoreRisk(item.getLevel()),
                        classifyRisk(item.getLevel())))
                .sorted(Comparator.comparing(SecurityPriorityItem::score).reversed())
                .limit(5)
                .toList();

        List<ActivityItem> recentActivity = items.stream()
                .sorted(Comparator.comparing(this::resolveRiskDate).reversed())
                .limit(5)
                .map(item -> new ActivityItem(
                        String.valueOf(item.getId()),
                        item.getName(),
                        item.getLevel(),
                        resolveRiskDate(item),
                        item.getStatus(),
                        null,
                        null,
                    null,
                        null))
                .toList();

        Integer globalScore = analyses.stream()
                .map(RiskAnalysis::getGlobalScore)
                .filter(score -> score != null)
                .max(Integer::compareTo)
                .orElseGet(() -> prioritizedItems.stream().map(SecurityPriorityItem::score).findFirst().orElse(0));

        return new SecuritySection(
                SectionState.READY,
                null,
                globalScore,
                classifyGlobalScore(globalScore),
                total,
                criticalOpen,
                openCount,
                closedCount,
                prioritizedItems,
                recentActivity);
    }

    private ConsolidatedSection buildConsolidatedSection(
            FunctionalSection functional,
            AutomationSection automation,
            PerformanceSection performance,
            SecuritySection security) {
        List<SectionState> states = List.of(functional.state(), automation.state(), performance.state(), security.state());
        SectionState state = states.stream().allMatch(current -> current == SectionState.NO_DATA)
                ? SectionState.NO_DATA
                : SectionState.READY;
        String message = state == SectionState.NO_DATA ? "Sin datos" : null;

        return new ConsolidatedSection(
                state,
                message,
                functional.quality().percentage(),
                functional.effectiveness().percentage(),
                functional.coverage().percentage(),
                automation.totalScripts(),
                automation.totalExecutions(),
                automation.successRate(),
            automation.failedExecutions(),
            automation.failedPercentage(),
                performance.totalReports(),
                security.totalVulnerabilities(),
                security.criticalOpen());
    }

    private <T> T capture(String section, List<SectionIssue> issues, Supplier<T> supplier) {
        try {
            return supplier.get();
        } catch (ResponseStatusException ex) {
            issues.add(new SectionIssue(section, mapState(ex), ex.getReason()));
            return fallback(section, ex.getReason(), mapState(ex));
        } catch (Exception ex) {
            issues.add(new SectionIssue(section, SectionState.TIMEOUT, ex.getMessage()));
            return fallback(section, ex.getMessage(), SectionState.TIMEOUT);
        }
    }

    @SuppressWarnings("unchecked")
    private <T> T fallback(String section, String message, SectionState state) {
        return switch (section) {
            case "functional" -> (T) new FunctionalSection(state, message, "N/A", 0,
                    emptyMetric(), emptyMetric(), emptyMetric(), List.of());
            case "automation" -> (T) new AutomationSection(state, message, 0, 0, 0, 0, 0, 0, 0, 0,
                    0D, 0D, 0D,
                    new AutomationTypeBreakdown(0, 0, 0, 0, 0, 0),
                    List.<AutomationHistoryBucket>of(),
                    List.<ActivityItem>of());
            case "performance" -> (T) new PerformanceSection(state, message, 0, null, 0, 0, 0, 0, LocalDateTime.now(), List.of());
            case "security" -> (T) new SecuritySection(state, message, null, null, 0, 0, 0, 0, List.of(), List.of());
            default -> throw new IllegalArgumentException("Unknown section " + section);
        };
    }

    private SectionState mapState(ResponseStatusException ex) {
        if (ex.getStatusCode() == HttpStatus.FORBIDDEN) {
            return SectionState.ACCESS_DENIED;
        }
        return SectionState.NO_DATA;
    }

    private AppliedFilters toAppliedFilters(ReportingDashboardAccessService.ReportingAccessContext context) {
        String projectId = context.projectIds().size() == 1 ? context.projectIds().get(0) : null;
        return new AppliedFilters(
                context.organizationId(),
                context.organizationName(),
                projectId,
                context.projectName(),
                context.dateFrom(),
                context.dateTo(),
                context.testType(),
                context.scriptType());
    }

    private List<ReportingFunctionalTestCaseView> filterTestCases(ReportingDashboardAccessService.ReportingAccessContext context) {
        if (context.projectIds().isEmpty()) {
            return List.of();
        }

        return testCaseRepository.findReportingFunctionalCasesByLibraryApplicationIds(context.projectIds()).stream()
                .filter(testCase -> between(resolveCaseDate(testCase), context.dateFrom(), context.dateTo()))
                .filter(testCase -> matchesTestType(testCase, context.testType()))
                .toList();
    }

    private List<TestCaseRequest> filterTestCaseRequests(ReportingDashboardAccessService.ReportingAccessContext context) {
        if (context.projectIds().isEmpty()) {
            return List.of();
        }

        return testCaseRequestRepository.findByLibraryApplicationIdInAndCreatedAtBetween(
                context.projectIds(),
                context.dateFrom(),
                context.dateTo());
    }

    private List<TestAutomation> filterAllAutomations(ReportingDashboardAccessService.ReportingAccessContext context) {
        if (context.projectIds().isEmpty()) {
            return List.of();
        }

        return context.projectIds().stream()
                .map(testAutomationRepository::findByLibraryApplication_IdAndDeletedAtIsNull)
                .flatMap(Collection::stream)
                .filter(automation -> matchesScriptType(automation, context.scriptType()))
                .toList();
    }

    private List<TestAutomation> filterAutomations(ReportingDashboardAccessService.ReportingAccessContext context) {
        if (context.projectIds().isEmpty()) {
            return List.of();
        }

        // Fix A: una sola query con IN (antes: N queries, una por proyecto). El
        // filtro de fecha/tipo se mantiene en memoria sobre el conjunto acotado por
        // tenant (los scripts son pocos); semántica idéntica a la versión previa.
        return testAutomationRepository.findByLibraryApplication_IdInAndDeletedAtIsNull(context.projectIds()).stream()
                .filter(automation -> between(resolveAutomationDate(automation), context.dateFrom(), context.dateTo()))
                .filter(automation -> matchesScriptType(automation, context.scriptType()))
                .toList();
    }

    private List<AutomationExecutionSummary> filterAutomationExecutions(ReportingDashboardAccessService.ReportingAccessContext context) {
        if (context.projectIds().isEmpty()) {
            return List.of();
        }

        // Fix A.2: filtrar ejecuciones por test_automation_id IN (...) en vez de por
        // library_application_id (que vive en test_automations y obliga a un JOIN que
        // impedía usar el índice (test_automation_id, created_at) → full scan ~30-45s).
        // Resolvemos los IDs de automations del tenant (query barata y acotada) y
        // aplicamos el scriptType sobre ellos; la ejecución siempre tiene testAutomation
        // (FK nullable=false), así filtrar por IDs preserva la semántica previa. Se usa
        // findByLibraryApplication_IdIn (sin deletedAt) para incluir ejecuciones de
        // automations soft-deleted, igual que antes.
        List<String> automationIds = testAutomationRepository
                .findByLibraryApplication_IdIn(context.projectIds()).stream()
                .filter(automation -> matchesScriptType(automation, context.scriptType()))
                .map(TestAutomation::getId)
                .toList();
        if (automationIds.isEmpty()) {
            return List.of();
        }
        return testAutomationExecutionRepository
                .findExecutionSummariesByAutomationIdsAndDateRange(
                        automationIds, context.dateFrom(), context.dateTo());
    }

    private boolean matchesTestType(ReportingFunctionalTestCaseView testCase, String filter) {
        if (filter == null) {
            return true;
        }
        if (testCase.getTestTypeId() == null) {
            return false;
        }
        
        String normalizedFilter = normalizeFilterValue(filter);
        if (normalizedFilter == null) {
            return true;
        }
        
        String normalizedTypeName = normalizeFilterValue(testCase.getTestTypeName());
        String normalizedTypeSlug = normalizeFilterValue(testCase.getTestTypeSlug());
        String typeId = String.valueOf(testCase.getTestTypeId());
        
        return normalizedFilter.equals(normalizedTypeName)
                || normalizedFilter.equals(normalizedTypeSlug)
                || normalizedFilter.equals(typeId);
    }

    private boolean matchesScriptType(TestAutomation automation, String filter) {
        if (filter == null) {
            return true;
        }
        if (automation.getType() == null) {
            return false;
        }
        return filter.equalsIgnoreCase(automation.getType().name());
    }

    private boolean matchesPerformanceScriptType(PerformanceScript script, String filter) {
        if (filter == null) {
            return true;
        }
        if (script == null || script.getScriptType() == null) {
            return false;
        }
        return filter.equalsIgnoreCase(script.getScriptType());
    }

    private void ensureSectionAccess(ReportingDashboardAccessService.ReportingAccessContext context,
            Permission permission,
            String sectionLabel) {
        if (!accessService.hasPermission(context, permission)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Sin permiso para consultar el apartado " + sectionLabel);
        }
    }

    private boolean between(LocalDateTime candidate, LocalDateTime from, LocalDateTime to) {
        if (candidate == null) {
            return false;
        }
        return !candidate.isBefore(from) && !candidate.isAfter(to);
    }

    private LocalDateTime resolveCaseDate(ReportingFunctionalTestCaseView testCase) {
        return Optional.ofNullable(testCase.getUpdatedAt()).orElse(testCase.getCreatedAt());
    }

    private LocalDateTime resolveActivityDate(ReportingFunctionalTestCaseView testCase) {
        return Optional.ofNullable(testCase.getExecutedAt())
                .orElse(Optional.ofNullable(testCase.getUpdatedAt()).orElse(testCase.getCreatedAt()));
    }

    private LocalDateTime resolveAutomationDate(TestAutomation automation) {
        return Optional.ofNullable(automation.getUpdatedAt()).orElse(automation.getCreatedAt());
    }

    private LocalDateTime resolvePerformanceDate(PerformanceExecution execution) {
        return Optional.ofNullable(execution.getExecutionStartedAt())
                .orElse(Optional.ofNullable(execution.getCreatedAt()).orElse(execution.getUpdatedAt()));
    }

    private LocalDateTime resolvePerformanceScriptDate(PerformanceScript script) {
        return Optional.ofNullable(script.getUpdatedAt()).orElse(script.getCreatedAt());
    }

    private LocalDateTime resolveRiskDate(RiskItem item) {
        return Optional.ofNullable(item.getUpdatedAt()).orElse(LocalDateTime.MIN);
    }

    private String resolveCaseLabel(ReportingFunctionalTestCaseView testCase) {
        JsonNode attributes = readJson(testCase.getAttributes());
        String title = readText(attributes, "title");
        return title != null ? title : testCase.getRandomId();
    }

    private boolean detectGherkin(ReportingFunctionalTestCaseView testCase) {
        String combined = safeText(testCase.getAttributes()) + " " + safeText(testCase.getSteps());
        return GHERKIN_KEYWORD.matcher(combined).find();
    }

    private boolean isStructurallyValid(ReportingFunctionalTestCaseView testCase, boolean gherkin, JsonNode attributes) {
        if (gherkin) {
            String combined = (safeText(testCase.getAttributes()) + " " + safeText(testCase.getSteps())).toLowerCase(Locale.ROOT);
            return combined.contains("feature")
                    && combined.contains("scenario")
                    && combined.contains("given")
                    && combined.contains("when")
                    && combined.contains("then");
        }

        String title = readText(attributes, "title");
        String description = readText(attributes, "description");
        String expectedResult = readText(attributes, "expected_result");
        if (title != null && description != null && expectedResult != null) {
            return true;
        }

        JsonNode stepsNode = readJson(testCase.getSteps());
        if (stepsNode.isArray() && !stepsNode.isEmpty()) {
            for (JsonNode step : stepsNode) {
                if (readText(step, "action") == null || readText(step, "expected_result") == null) {
                    return false;
                }
            }
            return true;
        }

        return false;
    }

    private JsonNode readJson(String raw) {
        if (raw == null || raw.isBlank()) {
            return objectMapper.createObjectNode();
        }
        try {
            return objectMapper.readTree(raw);
        } catch (Exception ignored) {
            return objectMapper.createObjectNode();
        }
    }

    private String readText(JsonNode node, String field) {
        if (node == null) {
            return null;
        }
        JsonNode child = node.get(field);
        if (child == null || child.isNull()) {
            return null;
        }
        String value = child.asText(null);
        return value == null || value.isBlank() ? null : value.trim();
    }

    private boolean readBooleanMetric(JsonNode node, String field, boolean defaultValue) {
        if (node == null) {
            return defaultValue;
        }
        JsonNode child = node.get(field);
        if (child == null || child.isNull()) {
            return defaultValue;
        }
        if (child.isBoolean()) {
            return child.asBoolean();
        }
        String text = child.asText();
        if (text == null || text.isBlank()) {
            return defaultValue;
        }
        return Boolean.parseBoolean(text);
    }

    private MetricBreakdown emptyMetric() {
        return metric(0, 0);
    }

    private MetricBreakdown metric(long numerator, long denominator) {
        return new MetricBreakdown(numerator, denominator, percentage(numerator, denominator));
    }

    private double percentage(long numerator, long denominator) {
        if (denominator <= 0) {
            return 0;
        }
        return Math.round(((double) numerator / denominator) * 10000.0) / 100.0;
    }

    private String resolveDetectedFormat(long gherkinCount, long traditionalCount) {
        if (gherkinCount > 0 && traditionalCount == 0) {
            return "GHERKIN";
        }
        if (traditionalCount > 0 && gherkinCount == 0) {
            return "TRADITIONAL";
        }
        return "MIXED";
    }

    private String formatBucket(YearMonth yearMonth) {
        return yearMonth.getMonth().getDisplayName(TextStyle.FULL, new Locale("es", "ES"))
                + " " + yearMonth.getYear();
    }

    private boolean isOpenStatus(String status) {
        if (status == null) {
            return true;
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        return !(normalized.equals("CLOSED") || normalized.equals("DONE") || normalized.equals("RESOLVED"));
    }

    private int scoreRisk(String level) {
        if (level == null) {
            return 0;
        }
        return switch (level.trim().toUpperCase(Locale.ROOT)) {
            case "CRITICAL", "CRITICA", "CRITICO" -> 75;
            case "HIGH", "ALTA", "ALTO" -> 48;
            case "MEDIUM", "MEDIA", "MEDIO" -> 27;
            case "LOW", "BAJA", "BAJO" -> 12;
            default -> 2;
        };
    }

    private String classifyRisk(String level) {
        if (level == null) {
            return "Info";
        }
        return switch (level.trim().toUpperCase(Locale.ROOT)) {
            case "CRITICAL", "CRITICA", "CRITICO" -> "Critical";
            case "HIGH", "ALTA", "ALTO" -> "High";
            case "MEDIUM", "MEDIA", "MEDIO" -> "Medium";
            case "LOW", "BAJA", "BAJO" -> "Low";
            default -> "Info";
        };
    }

    private String classifyGlobalScore(Integer score) {
        if (score == null) {
            return null;
        }
        if (score >= 75) {
            return "Critical";
        }
        if (score >= 48) {
            return "High";
        }
        if (score >= 27) {
            return "Medium";
        }
        if (score >= 12) {
            return "Low";
        }
        return "Info";
    }

    private Optional<Long> resolveRiskOrgId(String organizationId) {
        if (organizationId == null || organizationId.isBlank()) {
            return Optional.empty();
        }
        String normalized = organizationId.trim();
        if (normalized.matches("\\d+")) {
            return Optional.of(Long.parseLong(normalized));
        }

        String[] parts = normalized.split("-");
        String tail = parts.length == 5 ? parts[4] : normalized;
        if (!tail.matches("\\d+")) {
            return Optional.empty();
        }
        return Optional.of(Long.parseLong(tail));
    }

    private String safeText(String value) {
        return value == null ? "" : value;
    }

    private String translateExecutionStatus(TestAutomationExecution.ExecutionStatus status) {
        if (status == null) {
            return "Desconocido";
        }
        return switch (status) {
            case PASSED -> "Exitoso";
            case FAILED, ERROR, CANCELED -> "Fallido";
            case RUNNING -> "En ejecuci\u00f3n";
            default -> "Pendiente";
        };
    }

    private String normalizeAutomationExecutionStatus(TestAutomationExecution.ExecutionStatus status) {
        if (status == null) {
            return null;
        }
        return switch (status) {
            case PASSED -> "PASSED";
            case FAILED, ERROR, CANCELED -> "FAILED";
            case RUNNING -> "RUNNING";
            default -> status.name();
        };
    }

    private String normalizeFilterValue(String value) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().toLowerCase(Locale.ROOT)
                .replace('_', ' ')
                .replace('-', ' ')
                .replaceAll("\\s+", " ");
        return normalized.isBlank() ? null : normalized;
    }

    private String resolveExecutionCreator(TestAutomationExecution execution) {
        if (execution.getUser() != null) {
            String username = execution.getUser().getUsername();
            if (username != null && !username.isBlank()) {
                return username;
            }
        }
        return execution.getCreatedBy();
    }

    private String resolveDetectedFormatFromRequests(List<TestCaseRequest> requests) {
        long gherkinCount = requests.stream()
                .map(TestCaseRequest::getOutput)
                .filter(output -> output != null && GHERKIN_KEYWORD.matcher(output).find())
                .count();
        long traditionalCount = requests.size() - gherkinCount;
        return resolveDetectedFormat(gherkinCount, traditionalCount);
    }

    private Double extractCoveragePercentage(TestCaseRequest request) {
        return extractCoveragePercentage(readJson(request.getOutput()));
    }

    private Double extractCoveragePercentage(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return null;
        }

        if (node.isObject()) {
            // Priority 1: coverage_indicator.percentage
            JsonNode coverageIndicator = node.get("coverage_indicator");
            if (coverageIndicator != null && coverageIndicator.isObject()) {
                Double pct = parsePercentageNode(coverageIndicator.get("percentage"));
                if (pct != null) {
                    return pct;
                }
            }

            JsonNode coverageNode = node.get("coverage");
            
            // Si coverage es un objeto con structure {numerator, denominator, percentage}
            if (coverageNode != null && coverageNode.isObject()) {
                Double percentageValue = parsePercentageNode(coverageNode.get("percentage"));
                if (percentageValue != null) {
                    return percentageValue;
                }
            }
            
            // Si coverage es un valor directo (número o string)
            Double directCoverage = parsePercentageNode(coverageNode);
            if (directCoverage != null) {
                return directCoverage;
            }

            Double directCoveragePct = parsePercentageNode(node.get("coverage_pct"));
            if (directCoveragePct != null) {
                return directCoveragePct;
            }

            java.util.Iterator<JsonNode> iterator = node.elements();
            while (iterator.hasNext()) {
                Double nestedCoverage = extractCoveragePercentage(iterator.next());
                if (nestedCoverage != null) {
                    return nestedCoverage;
                }
            }
            return null;
        }

        if (node.isArray()) {
            for (JsonNode item : node) {
                Double nestedCoverage = extractCoveragePercentage(item);
                if (nestedCoverage != null) {
                    return nestedCoverage;
                }
            }
        }

        return null;
    }

    private Double parsePercentageNode(JsonNode node) {
        if (node == null || node.isNull()) {
            return null;
        }

        Double parsed = null;
        if (node.isNumber()) {
            parsed = node.asDouble();
        } else if (node.isTextual()) {
            String raw = node.asText().trim().replace("%", "");
            if (!raw.isEmpty()) {
                try {
                    parsed = Double.parseDouble(raw);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }

        if (parsed == null) {
            return null;
        }
        if (parsed >= 0 && parsed <= 1) {
            parsed *= 100;
        }
        return Math.round(parsed * 100.0) / 100.0;
    }

    private AutomationOutcome parseAutomationOutcome(String status) {
        String normalized = normalizeFilterValue(status);
        if (normalized == null) {
            return null;
        }
        return switch (normalized) {
            case "passed", "success", "successful", "exitoso", "exitosos" -> AutomationOutcome.PASSED;
            case "failed", "fallido", "fallidos", "error", "errores" -> AutomationOutcome.FAILED;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Estado de automatización no soportado");
        };
    }

    private boolean matchesAutomationOutcome(TestAutomationExecution execution, AutomationOutcome outcome) {
        if (outcome == null) {
            return true;
        }
        return switch (outcome) {
            case PASSED -> isSuccessfulAutomationExecution(execution);
            case FAILED -> isFailedAutomationExecution(execution);
        };
    }

    // ── Reporting Dashboard: helpers sobre la proyección sin LOBs (AutomationExecutionSummary) ──
    private boolean matchesAutomationOutcome(TestAutomationExecution.ExecutionStatus status, AutomationOutcome outcome) {
        if (outcome == null) {
            return true;
        }
        return switch (outcome) {
            case PASSED -> isSuccessfulStatus(status);
            case FAILED -> isFailedStatus(status);
        };
    }

    private boolean isSuccessfulStatus(TestAutomationExecution.ExecutionStatus status) {
        return status == TestAutomationExecution.ExecutionStatus.PASSED;
    }

    private boolean isFailedStatus(TestAutomationExecution.ExecutionStatus status) {
        return status == TestAutomationExecution.ExecutionStatus.FAILED
                || status == TestAutomationExecution.ExecutionStatus.ERROR
                || status == TestAutomationExecution.ExecutionStatus.CANCELED;
    }

    private String resolveExecutionCreator(AutomationExecutionSummary execution) {
        String username = execution.getCreatorUsername();
        if (username != null && !username.isBlank()) {
            return username;
        }
        return execution.getCreatedBy();
    }

    private boolean isSuccessfulAutomationExecution(TestAutomationExecution execution) {
        return execution != null && execution.getStatus() == TestAutomationExecution.ExecutionStatus.PASSED;
    }

    private boolean isFailedAutomationExecution(TestAutomationExecution execution) {
        if (execution == null || execution.getStatus() == null) {
            return false;
        }
        return execution.getStatus() == TestAutomationExecution.ExecutionStatus.FAILED
                || execution.getStatus() == TestAutomationExecution.ExecutionStatus.ERROR
                || execution.getStatus() == TestAutomationExecution.ExecutionStatus.CANCELED;
    }

    private String abbreviate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String normalized = value.trim().replaceAll("\\s+", " ");
        if (normalized.isEmpty()) {
            return null;
        }
        if (normalized.length() <= maxLength) {
            return normalized;
        }
        return normalized.substring(0, Math.max(0, maxLength - 3)) + "...";
    }

    private String resolveRequestCreator(com.kraken.models.TestCaseRequest request) {
        if (request.getUser() != null) {
            String displayName = request.getUser().getDisplayName();
            if (displayName != null && !displayName.isBlank()) {
                return displayName;
            }
        }
        if (request.getCreatedBy() != null && !request.getCreatedBy().isBlank()) {
            return request.getCreatedBy();
        }
        return "Usuario desconocido";
    }

    private String summarizeFunctionalRequest(com.kraken.models.TestCaseRequest request) {
        String input = abbreviate(request.getInputUser(), 80);
        StringBuilder detail = new StringBuilder();
        if (input != null) {
            detail.append("Input: ").append(input).append(" | ");
        }
        detail.append("Total: ").append(request.getTestCasesCount())
                .append(" | Aceptados: ").append(request.getAcceptedTestCases())
                .append(" | Modificados: ").append(request.getModifiedTestCases());
        return detail.toString();
    }

    private String resolveFunctionalRequestStatus(com.kraken.models.TestCaseRequest request) {
        if (request.getAcceptedTestCases() > 0 || request.getModifiedTestCases() > 0) {
            return "REVISADO";
        }
        return "GENERADO";
    }

    private List<ActivityItem> buildFunctionalRecentActivity(ReportingDashboardAccessService.ReportingAccessContext context) {
        if (context.projectIds().isEmpty()) {
            return List.of();
        }

        return testCaseRequestRepository
                .findTop5ByLibraryApplicationIdInAndCreatedAtBetweenOrderByCreatedAtDesc(
                        context.projectIds(),
                        context.dateFrom(),
                        context.dateTo())
                .stream()
                .map(request -> {
                    // Para mantener consistencia con reportes, la aceptación se calcula sobre el total generado.
                    long totalGenerated = Math.max(request.getTestCasesCount(), 0);
                    double acceptanceRaw = (totalGenerated > 0)
                            ? ((double) request.getAcceptedTestCases() / totalGenerated) * 100
                            : 0;
                    double acceptancePercentage = (double) Math.round(acceptanceRaw);

                    LocalDateTime reviewEnd = request.getReviewEndDate() != null
                            ? request.getReviewEndDate()
                            : request.getUpdatedAt();
                    Long reviewDurationMinutes = null;
                    String reviewDuration = null;

                    if (reviewEnd != null && request.getCreatedAt() != null && !reviewEnd.isBefore(request.getCreatedAt())) {
                        long totalSeconds = Duration.between(request.getCreatedAt(), reviewEnd).getSeconds();
                        reviewDurationMinutes = totalSeconds / 60;
                        reviewDuration = formatDurationMinutesSeconds(totalSeconds);
                    }
                    
                    return new ActivityItem(
                            request.getRequestId(),
                            resolveRequestCreator(request),
                            summarizeFunctionalRequest(request),
                            request.getCreatedAt(),
                            resolveFunctionalRequestStatus(request),
                            Long.valueOf(request.getDiscardedTestCases()),
                            acceptancePercentage,
                            reviewDurationMinutes,
                            reviewDuration);
                })
                .toList();
    }

    private String formatDurationMinutesSeconds(long totalSeconds) {
        long safeSeconds = Math.max(0, totalSeconds);
        long minutes = safeSeconds / 60;
        long seconds = safeSeconds % 60;
        return String.format(Locale.ROOT, "%02d:%02d", minutes, seconds);
    }

    public String getAutomationExecutionLog(String executionId) {
        try {
            TestAutomationExecution execution = testAutomationExecutionRepository.findById(executionId)
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ejecución no encontrada"));
            
            StringBuilder log = new StringBuilder();
            log.append("ID: ").append(execution.getId()).append("\n");
            log.append("Estado: ").append(translateExecutionStatus(execution.getStatus())).append("\n");
            log.append("Creado: ").append(execution.getCreatedAt()).append("\n");
            
            if (execution.getTestAutomation() != null) {
                log.append("Automatización: ").append(execution.getTestAutomation().getName()).append("\n");
                if (execution.getTestAutomation().getType() != null) {
                    log.append("Tipo: ").append(execution.getTestAutomation().getType().name()).append("\n");
                }
            }
            
            // Add execution details
            log.append("\n--- Detalles de Ejecución ---\n");
            if (execution.getStatus() != null) {
                log.append("Resultado: ").append(translateExecutionStatus(execution.getStatus())).append("\n");
            }
            
            if (execution.getCreatedAt() != null) {
                log.append("Fecha/Hora: ").append(execution.getCreatedAt()).append("\n");
            }
            
            return log.toString();
        } catch (ResponseStatusException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Error obteniendo log de ejecución", ex);
        }
    }

    private List<CoverageScenario> extractScenarios(JsonNode node) {
        JsonNode normalizedNode = normalizeJsonNode(node);
        if (normalizedNode == null || normalizedNode.isNull() || normalizedNode.isMissingNode()) {
            return List.of();
        }

        JsonNode details = extractCoverageDetail(normalizedNode);
        JsonNode requirements = details.get("requirements");
        if (requirements != null && requirements.isArray()) {
            List<CoverageScenario> list = parseScenariosArray(requirements);
            if (!list.isEmpty()) {
                return list;
            }
        }

        JsonNode nestedRequirements = findFirstArrayByFieldName(normalizedNode, "requirements");
        if (nestedRequirements != null) {
            List<CoverageScenario> list = parseScenariosArray(nestedRequirements);
            if (!list.isEmpty()) {
                return list;
            }
        }

        if (normalizedNode.isObject()) {
            JsonNode indicator = normalizeJsonNode(normalizedNode.get("coverage_indicator"));
            if (indicator != null && indicator.isObject()) {
                for (String key : new String[]{"scenarios", "covered_scenarios", "testCases", "test_cases"}) {
                    JsonNode arr = normalizeJsonNode(indicator.get(key));
                    if (arr != null && arr.isArray()) {
                        List<CoverageScenario> list = parseScenariosArray(arr);
                        if (!list.isEmpty()) return list;
                    }
                }
            }
            for (String key : new String[]{"scenarios", "covered_scenarios", "testCases", "test_cases"}) {
                JsonNode arr = normalizeJsonNode(normalizedNode.get(key));
                if (arr != null && arr.isArray()) {
                    List<CoverageScenario> list = parseScenariosArray(arr);
                    if (!list.isEmpty()) return list;
                }
            }
            return List.of();
        }
        if (normalizedNode.isArray()) {
            return parseScenariosArray(normalizedNode);
        }
        return List.of();
    }

    private List<CoverageScenario> parseScenariosArray(JsonNode arrayNode) {
        List<CoverageScenario> result = new ArrayList<>();
        for (JsonNode item : arrayNode) {
            String name = readText(item, "name");
            if (name == null) continue;
            boolean covered = readBooleanMetric(item, "covered", false);
            List<String> testCases = new ArrayList<>();
            JsonNode tcNode = item.get("testCases");
            if (tcNode == null) tcNode = item.get("test_cases");
            if (tcNode != null && tcNode.isArray()) {
                for (JsonNode tc : tcNode) {
                    if (!tc.isNull()) testCases.add(tc.asText());
                }
            }
            result.add(new CoverageScenario(name, covered, testCases));
        }
        return result;
    }

    private JsonNode extractCoverageDetail(JsonNode node) {
        JsonNode normalizedNode = normalizeJsonNode(node);
        if (normalizedNode == null || normalizedNode.isNull() || normalizedNode.isMissingNode()) {
            return objectMapper.createObjectNode();
        }

        JsonNode details = normalizeJsonNode(normalizedNode.get("details"));
        if (details != null && details.isObject()) {
            return details;
        }

        JsonNode output = normalizeJsonNode(normalizedNode.get("output"));
        if (output != null && output.isObject()) {
            JsonNode nestedDetails = normalizeJsonNode(output.get("details"));
            if (nestedDetails != null && nestedDetails.isObject()) {
                return nestedDetails;
            }
        }

        JsonNode deepDetails = findFirstObjectByFieldName(normalizedNode, "details");
        if (deepDetails != null) {
            return deepDetails;
        }

        JsonNode requirements = findFirstArrayByFieldName(normalizedNode, "requirements");
        if (requirements != null) {
            return objectMapper.createObjectNode().set("requirements", requirements);
        }

        return objectMapper.createObjectNode();
    }

    private boolean hasCoverageData(JsonNode node) {
        JsonNode details = extractCoverageDetail(node);
        if (details != null && details.isObject() && details.size() > 0) {
            return true;
        }
        return !extractScenarios(node).isEmpty();
    }

    private JsonNode normalizeJsonNode(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return node;
        }
        if (!node.isTextual()) {
            return node;
        }

        String raw = node.asText();
        if (raw == null || raw.isBlank()) {
            return objectMapper.createObjectNode();
        }

        String trimmed = raw.trim();
        if (!(trimmed.startsWith("{") || trimmed.startsWith("["))) {
            return node;
        }

        try {
            return objectMapper.readTree(trimmed);
        } catch (Exception ignored) {
            return node;
        }
    }

    private JsonNode findFirstObjectByFieldName(JsonNode node, String fieldName) {
        JsonNode normalizedNode = normalizeJsonNode(node);
        if (normalizedNode == null || normalizedNode.isNull() || normalizedNode.isMissingNode()) {
            return null;
        }

        if (normalizedNode.isObject()) {
            JsonNode candidate = normalizeJsonNode(normalizedNode.get(fieldName));
            if (candidate != null && candidate.isObject()) {
                return candidate;
            }

            java.util.Iterator<JsonNode> iterator = normalizedNode.elements();
            while (iterator.hasNext()) {
                JsonNode found = findFirstObjectByFieldName(iterator.next(), fieldName);
                if (found != null) {
                    return found;
                }
            }
        }

        if (normalizedNode.isArray()) {
            for (JsonNode item : normalizedNode) {
                JsonNode found = findFirstObjectByFieldName(item, fieldName);
                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }

    private JsonNode findFirstArrayByFieldName(JsonNode node, String fieldName) {
        JsonNode normalizedNode = normalizeJsonNode(node);
        if (normalizedNode == null || normalizedNode.isNull() || normalizedNode.isMissingNode()) {
            return null;
        }

        if (normalizedNode.isObject()) {
            JsonNode candidate = normalizeJsonNode(normalizedNode.get(fieldName));
            if (candidate != null && candidate.isArray()) {
                return candidate;
            }

            java.util.Iterator<JsonNode> iterator = normalizedNode.elements();
            while (iterator.hasNext()) {
                JsonNode found = findFirstArrayByFieldName(iterator.next(), fieldName);
                if (found != null) {
                    return found;
                }
            }
        }

        if (normalizedNode.isArray()) {
            for (JsonNode item : normalizedNode) {
                JsonNode found = findFirstArrayByFieldName(item, fieldName);
                if (found != null) {
                    return found;
                }
            }
        }

        return null;
    }

    private enum AutomationOutcome {
        PASSED,
        FAILED
    }
}

