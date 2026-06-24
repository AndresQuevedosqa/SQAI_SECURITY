package com.kraken.dto.responses.v1.reporting;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.util.List;

public record ReportingDashboardResponseDTO(
        AppliedFilters filters,
        ConsolidatedSection consolidated,
        FunctionalSection functional,
        AutomationSection automation,
        PerformanceSection performance,
        SecuritySection security,
        List<SectionIssue> issues) {

    public enum SectionState {
        READY,
        NO_DATA,
        TIMEOUT,
        ACCESS_DENIED
    }

    public record AppliedFilters(
            String organizationId,
            String organizationName,
            String projectId,
            String projectName,
            LocalDateTime dateFrom,
            LocalDateTime dateTo,
            String testType,
            String scriptType) {
    }

    public record SectionIssue(String section, SectionState state, String message) {
    }

    public record ActivityItem(
            String id,
            String label,
            String detail,
            LocalDateTime occurredAt,
            String status,
            Long discardedTestCases,
            Double acceptancePercentage,
            Long reviewDurationMinutes,
            String reviewDuration) {
    }


    public record MetricBreakdown(long numerator, long denominator, double percentage) {
    }

    public record FunctionalSection(
            SectionState state,
            String message,
            String detectedFormat,
            long totalCases,
            MetricBreakdown quality,
            MetricBreakdown effectiveness,
            MetricBreakdown coverage,
            List<ActivityItem> recentActivity) {
    }

    public record FunctionalCoverageItem(
            Long id,
            String requestId,
            double coveragePercentage,
            LocalDateTime createdAt) {
    }

    public record CoverageScenario(
            String name,
            boolean covered,
            List<String> testCases) {
    }

    public record FunctionalCoverageDetail(
            Long executionId,
            LocalDateTime executedAt,
            JsonNode detail,
            List<CoverageScenario> scenarios) {
    }

    public record AutomationHistoryBucket(
            String bucket,
            long totalExecutions,
            long successfulExecutions,
            long failedExecutions) {
    }

    public record AutomationTypeBreakdown(
            long webScripts,
            long apiScripts,
            long mixedScripts,
            long webExecutions,
            long apiExecutions,
            long mixedExecutions) {
    }

    public record AutomationSection(
            SectionState state,
            String message,
            long totalScripts,
            long webScripts,
            long apiScripts,
            long totalExecutions,
            long webExecutions,
            long apiExecutions,
            long successfulExecutions,
            long failedExecutions,
            double successfulPercentage,
            double failedPercentage,
            double successRate,
            AutomationTypeBreakdown typeBreakdown,
            List<AutomationHistoryBucket> history,
            List<ActivityItem> recentActivity) {
    }

    public record AutomationExecutionItem(
            String executionId,
            String testAutomationId,
            String name,
            String createdBy,
            String automationType,
            LocalDateTime createdAt,
            String status) {
    }

    public record PerformanceReportItem(
            String executionId,
            String label,
            LocalDateTime executedAt,
            String status,
            Long avgResponseTimeMs,
            Long totalErrors) {
    }

    public record PerformanceSection(
            SectionState state,
            String message,
            long totalReports,
            Double averageResponseTimeMs,
            int totalScripts,
            int postmanScripts,
            int swaggerScripts,
            int apiScripts,
            LocalDateTime generatedAt,
            List<PerformanceReportItem> recentReports) {
    }

    public record SecurityPriorityItem(
            Long riskItemId,
            String name,
            String level,
            String status,
            int score,
            String classification) {
    }

    public record SecuritySection(
            SectionState state,
            String message,
            Integer globalScore,
            String classification,
            long totalVulnerabilities,
            long criticalOpen,
            long openCount,
            long closedCount,
            List<SecurityPriorityItem> prioritizedItems,
            List<ActivityItem> recentActivity) {
    }

    public record ConsolidatedSection(
            SectionState state,
            String message,
            double functionalQuality,
            double functionalEffectiveness,
            double functionalCoverage,
            long automationTotalScripts,
            long automationExecutions,
            double automationSuccessRate,
            long automationFailedExecutions,
            double automationFailedRate,
            long performanceReports,
            long securityVulnerabilities,
            long securityCriticalOpen) {
    }
}