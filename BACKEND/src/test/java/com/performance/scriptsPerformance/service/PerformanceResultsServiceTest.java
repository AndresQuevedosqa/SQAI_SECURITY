package com.performance.scriptsPerformance.service;

import com.performance.scriptsPerformance.dto.ChartDataDto;
import com.performance.scriptsPerformance.dto.FailureAnalysisDto;
import com.performance.scriptsPerformance.dto.MetricsDto;
import com.performance.scriptsPerformance.dto.ResultsComparisonDto;
import com.performance.scriptsPerformance.entity.PerformanceExecution;
import com.performance.scriptsPerformance.entity.PerformanceExecutionResult;
import com.performance.scriptsPerformance.exception.UnauthorizedScriptAccessException;
import com.performance.scriptsPerformance.repository.PerformanceExecutionRepository;
import com.performance.scriptsPerformance.repository.PerformanceExecutionResultRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class PerformanceResultsServiceTest {

    private PerformanceExecutionRepository executionRepository;
    private PerformanceExecutionResultRepository executionResultRepository;
    private PerformanceResultsService service;

    @BeforeEach
    void setUp() {
        executionRepository = mock(PerformanceExecutionRepository.class);
        executionResultRepository = mock(PerformanceExecutionResultRepository.class);
        service = new PerformanceResultsService(executionRepository, executionResultRepository);
    }

    @Test
    void should_returnZeroMetrics_whenResultsAreEmpty_givenCalculateMetrics() {
        MetricsDto metrics = service.calculateMetrics(List.of());

        assertEquals(0L, metrics.getTotalRequests());
        assertEquals(0L, metrics.getTotalErrors());
        assertEquals(0.0, metrics.getErrorRate());
        assertEquals(0L, metrics.getP95ResponseTimeMs());
        assertEquals(0L, metrics.getP99ResponseTimeMs());
    }

    @Test
    void should_calculateP95P99AndErrorRate_whenDatasetProvided_givenCalculateMetrics() {
        List<PerformanceExecutionResult> results = List.of(
            result(1, 100L, true, null),
            result(1, 200L, false, "timeout"),
            result(1, 300L, true, null),
            result(1, 400L, true, null),
            result(1, 500L, false, "connection refused")
        );

        MetricsDto metrics = service.calculateMetrics(results);

        assertEquals(5L, metrics.getTotalRequests());
        assertEquals(2L, metrics.getTotalErrors());
        assertEquals(40.0, metrics.getErrorRate());
        assertEquals(300L, metrics.getAvgResponseTimeMs());
        assertEquals(100L, metrics.getMinResponseTimeMs());
        assertEquals(500L, metrics.getMaxResponseTimeMs());
        assertEquals(500L, metrics.getP95ResponseTimeMs());
        assertEquals(500L, metrics.getP99ResponseTimeMs());
    }

    @Test
    void should_groupFailuresByTypeAndStep_whenErrorsExist_givenAnalyzeFailures() {
        List<PerformanceExecutionResult> results = List.of(
            result(1, 120L, false, "timeout reading from upstream"),
            result(1, 130L, false, "connection refused by target"),
            result(2, 140L, false, "assert expected status 200"),
            result(2, 110L, true, null)
        );

        FailureAnalysisDto analysis = service.analyzeFailures(results);

        assertEquals(3L, analysis.getTotalFailures());
        assertEquals(1L, analysis.getFailuresByType().get("timeout"));
        assertEquals(1L, analysis.getFailuresByType().get("connection"));
        assertEquals(1L, analysis.getFailuresByType().get("assertion"));
        assertEquals(2L, analysis.getFailuresByStep().get("step-1"));
        assertEquals(1L, analysis.getFailuresByStep().get("step-2"));
        assertNotNull(analysis.getFailureTrendChart());
        assertEquals("line", analysis.getFailureTrendChart().getChartType());
    }

    @Test
    void should_buildPercentileChartPerStep_whenResultsAvailable_givenGeneratePercentileChart() {
        List<PerformanceExecutionResult> results = List.of(
            result(1, 100L, true, null),
            result(1, 200L, true, null),
            result(2, 300L, true, null),
            result(2, 500L, true, null)
        );

        ChartDataDto chart = service.generatePercentileChart(results);

        assertEquals("bar", chart.getChartType());
        assertEquals(List.of("step-1", "step-2"), chart.getLabels());
        assertEquals(List.of(100.0, 300.0), chart.getSeries().get("p50"));
        assertEquals(List.of(200.0, 500.0), chart.getSeries().get("p95"));
        assertEquals(List.of(200.0, 500.0), chart.getSeries().get("p99"));
    }

    @Test
    void should_buildErrorRateChartWithBuckets_whenDatasetProvided_givenGenerateErrorRateChart() {
        List<PerformanceExecutionResult> results = List.of(
            result(1, 100L, true, null),
            result(1, 100L, false, "timeout"),
            result(1, 100L, true, null),
            result(1, 100L, false, "assert failed")
        );

        ChartDataDto chart = service.generateErrorRateChart(results);

        assertEquals("line", chart.getChartType());
        assertFalse(chart.getLabels().isEmpty());
        assertNotNull(chart.getSeries().get("errorRate"));
        assertEquals(chart.getLabels().size(), chart.getSeries().get("errorRate").size());
    }

    @Test
    void should_calculateDeltasWithSign_whenComparingExecutions_givenCompareExecutions() {
        PerformanceExecution currentExec = execution("exec-current", "org-1",
            LocalDateTime.now().minusSeconds(2), LocalDateTime.now());
        PerformanceExecution refExec = execution("exec-ref", "org-1",
            LocalDateTime.now().minusSeconds(4), LocalDateTime.now());

        when(executionRepository.findActiveById("exec-current")).thenReturn(Optional.of(currentExec));
        when(executionRepository.findActiveById("exec-ref")).thenReturn(Optional.of(refExec));

        when(executionResultRepository.findByExecutionIdOrderByStepOrder("exec-current")).thenReturn(List.of(
            result(1, 100L, true, null),
            result(1, 200L, false, "timeout")
        ));

        when(executionResultRepository.findByExecutionIdOrderByStepOrder("exec-ref")).thenReturn(List.of(
            result(1, 200L, true, null),
            result(1, 400L, true, null)
        ));

        ResultsComparisonDto comparison = service.compareExecutions("exec-current", "exec-ref", "org-1");

        assertNotNull(comparison);
        assertEquals(-150L, comparison.getAvgResponseTimeDeltaMs());
        assertEquals(-200L, comparison.getP95DeltaMs());
        assertEquals(-200L, comparison.getP99DeltaMs());
        assertEquals(50.0, comparison.getErrorRateDelta());
        assertEquals(0.5, comparison.getThroughputDeltaRps());
        assertTrue(comparison.getSummary().contains("Mejora") || comparison.getSummary().contains("Degradacion"));
    }

    @Test
    void should_throwUnauthorized_whenOrganizationDoesNotMatch_givenCalculateMetricsByExecutionId() {
        PerformanceExecution execution = execution("exec-1", "org-owner",
            LocalDateTime.now().minusSeconds(3), LocalDateTime.now());
        when(executionRepository.findActiveById("exec-1")).thenReturn(Optional.of(execution));

        assertThrows(
            UnauthorizedScriptAccessException.class,
            () -> service.calculateMetrics("exec-1", "org-other")
        );
    }

    @Test
    void should_exportCsvWithoutScriptOrSecrets_whenExecutionExists_givenExportResultsAsCsv() {
        PerformanceExecution execution = execution("exec-csv", "org-1",
            LocalDateTime.now().minusSeconds(1), LocalDateTime.now());
        when(executionRepository.findActiveById("exec-csv")).thenReturn(Optional.of(execution));
        when(executionResultRepository.findByExecutionIdOrderByStepOrder("exec-csv")).thenReturn(List.of(
            result(1, 123L, false, "timeout in downstream service")
        ));

        String csv = service.exportResultsAsCsv("exec-csv", "org-1");

        assertTrue(csv.startsWith("executionId,stepOrder,requestMethod"));
        assertTrue(csv.contains("exec-csv"));
        assertFalse(csv.contains("scriptId"));
        assertFalse(csv.contains("Authorization"));
    }

    @Test
    void should_exportMinimalPdf_whenExecutionExists_givenExportResultsAsPdf() {
        PerformanceExecution execution = execution("exec-pdf", "org-1",
            LocalDateTime.now().minusSeconds(2), LocalDateTime.now());
        when(executionRepository.findActiveById("exec-pdf")).thenReturn(Optional.of(execution));
        when(executionResultRepository.findByExecutionIdOrderByStepOrder("exec-pdf")).thenReturn(List.of(
            result(1, 100L, true, null),
            result(1, 200L, false, "connection refused")
        ));

        byte[] pdf = service.exportResultsAsPdf("exec-pdf", "org-1");
        String pdfHeader = new String(pdf, 0, Math.min(pdf.length, 8));

        assertNotNull(pdf);
        assertTrue(pdf.length > 100);
        assertTrue(pdfHeader.startsWith("%PDF-1.4"));
    }

    private PerformanceExecution execution(String id, String orgId, LocalDateTime start, LocalDateTime end) {
        return PerformanceExecution.builder()
            .id(id)
            .organizationId(orgId)
            .executionStartedAt(start)
            .executionEndedAt(end)
            .build();
    }

    private PerformanceExecutionResult result(int stepOrder, Long responseTimeMs, boolean success, String errorMessage) {
        return PerformanceExecutionResult.builder()
            .executionId("exec")
            .organizationId("org-1")
            .stepId("step-" + stepOrder)
            .stepOrder(stepOrder)
            .requestMethod("GET")
            .requestUrl("/api/test")
            .responseStatusCode(success ? 200 : 500)
            .responseTimeMs(responseTimeMs)
            .isSuccess(success)
            .errorMessage(errorMessage)
            .build();
    }
}
