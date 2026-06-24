package com.performance.scriptsPerformance.service;

import com.performance.scriptsPerformance.dto.ChartDataDto;
import com.performance.scriptsPerformance.dto.FailureAnalysisDto;
import com.performance.scriptsPerformance.dto.MetricsDto;
import com.performance.scriptsPerformance.dto.ResultsComparisonDto;
import com.performance.scriptsPerformance.entity.PerformanceExecution;
import com.performance.scriptsPerformance.entity.PerformanceExecutionResult;
import com.performance.scriptsPerformance.exception.ExecutionNotFoundException;
import com.performance.scriptsPerformance.exception.UnauthorizedScriptAccessException;
import com.performance.scriptsPerformance.repository.PerformanceExecutionRepository;
import com.performance.scriptsPerformance.repository.PerformanceExecutionResultRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Servicio de analisis y exportacion de resultados de performance.
 * Cubre calculo de metricas, analisis de fallos, datos de charts y exportes PDF/CSV.
 */
@Service
@RequiredArgsConstructor
@Transactional
public class PerformanceResultsService {

    private final PerformanceExecutionRepository executionRepository;
    private final PerformanceExecutionResultRepository executionResultRepository;

    /**
     * Calcula metricas agregadas sobre una lista de resultados crudos.
     */
    @Transactional(readOnly = true)
    public MetricsDto calculateMetrics(List<PerformanceExecutionResult> executionResults) {
        if (executionResults == null || executionResults.isEmpty()) {
            return MetricsDto.builder()
                .totalRequests(0L)
                .totalErrors(0L)
                .errorRate(0.0)
                .avgResponseTimeMs(0L)
                .minResponseTimeMs(0L)
                .maxResponseTimeMs(0L)
                .p95ResponseTimeMs(0L)
                .p99ResponseTimeMs(0L)
                .throughputRps(0.0)
                .build();
        }

        long totalRequests = executionResults.size();
        long totalErrors = executionResults.stream()
            .filter(r -> Boolean.FALSE.equals(r.getIsSuccess()))
            .count();

        List<Long> responseTimes = executionResults.stream()
            .map(PerformanceExecutionResult::getResponseTimeMs)
            .filter(v -> v != null && v >= 0)
            .sorted()
            .collect(Collectors.toList());

        long avg = responseTimes.isEmpty()
            ? 0L
            : Math.round(responseTimes.stream().mapToLong(Long::longValue).average().orElse(0.0));

        long min = responseTimes.isEmpty() ? 0L : responseTimes.get(0);
        long max = responseTimes.isEmpty() ? 0L : responseTimes.get(responseTimes.size() - 1);

        long p95 = calculatePercentile(responseTimes, 95);
        long p99 = calculatePercentile(responseTimes, 99);

        double errorRate = totalRequests == 0 ? 0.0 : (double) totalErrors * 100.0 / totalRequests;

        return MetricsDto.builder()
            .totalRequests(totalRequests)
            .totalErrors(totalErrors)
            .errorRate(round(errorRate, 2))
            .avgResponseTimeMs(avg)
            .minResponseTimeMs(min)
            .maxResponseTimeMs(max)
            .p95ResponseTimeMs(p95)
            .p99ResponseTimeMs(p99)
            .throughputRps(0.0)
            .build();
    }

    /**
     * Calcula metricas de una ejecucion persistida.
     */
    @Transactional(readOnly = true)
    public MetricsDto calculateMetrics(String executionId, String organizationId) {
        PerformanceExecution execution = getExecutionOrThrow(executionId, organizationId);
        List<PerformanceExecutionResult> results = executionResultRepository.findByExecutionIdOrderByStepOrder(executionId);

        MetricsDto metrics = calculateMetrics(results);
        metrics.setThroughputRps(calculateThroughput(execution, metrics.getTotalRequests()));
        return metrics;
    }

    /**
     * Analiza fallos por tipo y por step.
     */
    @Transactional(readOnly = true)
    public FailureAnalysisDto analyzeFailures(List<PerformanceExecutionResult> executionResults) {
        if (executionResults == null || executionResults.isEmpty()) {
            return FailureAnalysisDto.builder()
                .totalFailures(0L)
                .failuresByType(Collections.emptyMap())
                .failuresByStep(Collections.emptyMap())
                .failureTrendChart(ChartDataDto.builder()
                    .chartType("line")
                    .title("Evolucion de errores")
                    .labels(Collections.emptyList())
                    .series(Collections.emptyMap())
                    .build())
                .build();
        }

        List<PerformanceExecutionResult> failed = executionResults.stream()
            .filter(r -> Boolean.FALSE.equals(r.getIsSuccess()))
            .toList();

        Map<String, Long> byType = failed.stream()
            .collect(Collectors.groupingBy(r -> detectFailureType(r.getErrorMessage()), Collectors.counting()));

        Map<String, Long> byStep = failed.stream()
            .collect(Collectors.groupingBy(r -> "step-" + r.getStepOrder(), Collectors.counting()));

        ChartDataDto trend = generateErrorTrendFromResults(executionResults);

        return FailureAnalysisDto.builder()
            .totalFailures((long) failed.size())
            .failuresByType(byType)
            .failuresByStep(byStep)
            .failureTrendChart(trend)
            .build();
    }

    /**
     * Analiza fallos de una ejecucion persistida.
     */
    @Transactional(readOnly = true)
    public FailureAnalysisDto analyzeFailures(String executionId, String organizationId) {
        getExecutionOrThrow(executionId, organizationId);
        List<PerformanceExecutionResult> results = executionResultRepository.findByExecutionIdOrderByStepOrder(executionId);
        return analyzeFailures(results);
    }

    /**
     * Genera chart de percentiles por step para render frontend (JSON data).
     */
    @Transactional(readOnly = true)
    public ChartDataDto generatePercentileChart(List<PerformanceExecutionResult> executionResults) {
        Map<Integer, List<Long>> byStep = executionResults == null
            ? Collections.emptyMap()
            : executionResults.stream()
                .filter(r -> r.getResponseTimeMs() != null && r.getResponseTimeMs() >= 0)
                .collect(Collectors.groupingBy(PerformanceExecutionResult::getStepOrder,
                    Collectors.mapping(PerformanceExecutionResult::getResponseTimeMs, Collectors.toList())));

        List<Integer> steps = new ArrayList<>(byStep.keySet());
        Collections.sort(steps);

        List<String> labels = steps.stream().map(s -> "step-" + s).toList();
        List<Double> p50 = new ArrayList<>();
        List<Double> p95 = new ArrayList<>();
        List<Double> p99 = new ArrayList<>();

        for (Integer step : steps) {
            List<Long> values = byStep.get(step);
            Collections.sort(values);
            p50.add((double) calculatePercentile(values, 50));
            p95.add((double) calculatePercentile(values, 95));
            p99.add((double) calculatePercentile(values, 99));
        }

        Map<String, List<Double>> series = new LinkedHashMap<>();
        series.put("p50", p50);
        series.put("p95", p95);
        series.put("p99", p99);

        return ChartDataDto.builder()
            .chartType("bar")
            .title("Percentiles por step")
            .labels(labels)
            .series(series)
            .build();
    }

    /**
     * Genera chart de percentiles para una ejecucion persistida.
     */
    @Transactional(readOnly = true)
    public ChartDataDto generatePercentileChart(String executionId, String organizationId) {
        getExecutionOrThrow(executionId, organizationId);
        List<PerformanceExecutionResult> results = executionResultRepository.findByExecutionIdOrderByStepOrder(executionId);
        return generatePercentileChart(results);
    }

    /**
     * Genera chart de tasa de error en el tiempo para render frontend (JSON data).
     */
    @Transactional(readOnly = true)
    public ChartDataDto generateErrorRateChart(List<PerformanceExecutionResult> executionResults) {
        if (executionResults == null || executionResults.isEmpty()) {
            return ChartDataDto.builder()
                .chartType("line")
                .title("Tasa de error")
                .labels(Collections.emptyList())
                .series(Collections.emptyMap())
                .build();
        }

        int bucketSize = Math.max(1, executionResults.size() / 10);
        List<String> labels = new ArrayList<>();
        List<Double> rates = new ArrayList<>();

        for (int i = 0; i < executionResults.size(); i += bucketSize) {
            int end = Math.min(i + bucketSize, executionResults.size());
            List<PerformanceExecutionResult> bucket = executionResults.subList(i, end);
            long errors = bucket.stream().filter(r -> Boolean.FALSE.equals(r.getIsSuccess())).count();
            double rate = bucket.isEmpty() ? 0.0 : (double) errors * 100.0 / bucket.size();
            labels.add("req-" + (i + 1) + "-" + end);
            rates.add(round(rate, 2));
        }

        Map<String, List<Double>> series = new LinkedHashMap<>();
        series.put("errorRate", rates);

        return ChartDataDto.builder()
            .chartType("line")
            .title("Tasa de error en el tiempo")
            .labels(labels)
            .series(series)
            .build();
    }

    /**
     * Genera chart de tasa de error para una ejecucion persistida.
     */
    @Transactional(readOnly = true)
    public ChartDataDto generateErrorRateChart(String executionId, String organizationId) {
        getExecutionOrThrow(executionId, organizationId);
        List<PerformanceExecutionResult> results = executionResultRepository.findByExecutionIdOrderByStepOrder(executionId);
        return generateErrorRateChart(results);
    }

    /**
     * Compara dos ejecuciones y retorna deltas con signo (mejora/degradacion).
     */
    @Transactional(readOnly = true)
    public ResultsComparisonDto compareExecutions(String currentExecutionId, String referenceExecutionId, String organizationId) {
        MetricsDto current = calculateMetrics(currentExecutionId, organizationId);
        MetricsDto reference = calculateMetrics(referenceExecutionId, organizationId);

        Long avgDelta = delta(current.getAvgResponseTimeMs(), reference.getAvgResponseTimeMs());
        Long p95Delta = delta(current.getP95ResponseTimeMs(), reference.getP95ResponseTimeMs());
        Long p99Delta = delta(current.getP99ResponseTimeMs(), reference.getP99ResponseTimeMs());
        Double errorRateDelta = delta(current.getErrorRate(), reference.getErrorRate());
        Double throughputDelta = delta(current.getThroughputRps(), reference.getThroughputRps());

        return ResultsComparisonDto.builder()
            .currentMetrics(current)
            .referenceMetrics(reference)
            .avgResponseTimeDeltaMs(avgDelta)
            .p95DeltaMs(p95Delta)
            .p99DeltaMs(p99Delta)
            .errorRateDelta(errorRateDelta)
            .throughputDeltaRps(throughputDelta)
            .summary(buildComparisonSummary(avgDelta, errorRateDelta, throughputDelta))
            .build();
    }

    /**
     * Exporta resultados de ejecucion como PDF (bytes).
     * RN-11: no incluye script ni secretos; solo metricas agregadas y fallos.
     */
    @Transactional(readOnly = true)
    public byte[] exportResultsAsPdf(String executionId, String organizationId) {
        MetricsDto metrics = calculateMetrics(executionId, organizationId);
        FailureAnalysisDto failures = analyzeFailures(executionId, organizationId);

        List<String> lines = new ArrayList<>();
        lines.add("Reporte de Performance");
        lines.add("Execution ID: " + executionId);
        lines.add("Fecha: " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        lines.add("Total Requests: " + metrics.getTotalRequests());
        lines.add("Total Errors: " + metrics.getTotalErrors());
        lines.add(String.format(Locale.ROOT, "Error Rate: %.2f%%", metrics.getErrorRate()));
        lines.add("Avg Response Time: " + metrics.getAvgResponseTimeMs() + " ms");
        lines.add("P95: " + metrics.getP95ResponseTimeMs() + " ms");
        lines.add("P99: " + metrics.getP99ResponseTimeMs() + " ms");
        lines.add(String.format(Locale.ROOT, "Throughput: %.2f req/s", metrics.getThroughputRps()));
        lines.add("Fallos por tipo: " + failures.getFailuresByType());
        lines.add("Fallos por step: " + failures.getFailuresByStep());

        return buildSimplePdf(lines);
    }

    /**
     * Exporta resultados de ejecucion como CSV textual.
     * RN-11: no incluye script ni secretos.
     */
    @Transactional(readOnly = true)
    public String exportResultsAsCsv(String executionId, String organizationId) {
        getExecutionOrThrow(executionId, organizationId);
        List<PerformanceExecutionResult> results = executionResultRepository.findByExecutionIdOrderByStepOrder(executionId);

        StringBuilder csv = new StringBuilder();
        csv.append("executionId,stepOrder,requestMethod,responseStatusCode,responseTimeMs,isSuccess,errorType,errorMessage")
            .append("\n");

        for (PerformanceExecutionResult r : results) {
            csv.append(escapeCsv(executionId)).append(',')
                .append(r.getStepOrder() != null ? r.getStepOrder() : "")
                .append(',')
                .append(escapeCsv(r.getRequestMethod()))
                .append(',')
                .append(r.getResponseStatusCode() != null ? r.getResponseStatusCode() : "")
                .append(',')
                .append(r.getResponseTimeMs() != null ? r.getResponseTimeMs() : "")
                .append(',')
                .append(r.getIsSuccess() != null ? r.getIsSuccess() : "")
                .append(',')
                .append(escapeCsv(detectFailureType(r.getErrorMessage())))
                .append(',')
                .append(escapeCsv(r.getErrorMessage()))
                .append('\n');
        }

        return csv.toString();
    }

    private PerformanceExecution getExecutionOrThrow(String executionId, String organizationId) {
        PerformanceExecution execution = executionRepository.findActiveById(executionId)
            .orElseThrow(() -> new ExecutionNotFoundException(executionId));

        if (!execution.getOrganizationId().equals(organizationId)) {
            throw new UnauthorizedScriptAccessException(organizationId, executionId);
        }
        return execution;
    }

    private ChartDataDto generateErrorTrendFromResults(List<PerformanceExecutionResult> results) {
        Map<String, List<Double>> series = new LinkedHashMap<>();
        List<String> labels = new ArrayList<>();
        List<Double> values = new ArrayList<>();

        int idx = 1;
        for (PerformanceExecutionResult r : results) {
            labels.add("r" + idx++);
            values.add(Boolean.FALSE.equals(r.getIsSuccess()) ? 1.0 : 0.0);
        }

        series.put("isError", values);

        return ChartDataDto.builder()
            .chartType("line")
            .title("Evolucion de fallos")
            .labels(labels)
            .series(series)
            .build();
    }

    private long calculatePercentile(List<Long> sortedValues, int percentile) {
        if (sortedValues == null || sortedValues.isEmpty()) {
            return 0L;
        }
        if (percentile <= 0) {
            return sortedValues.get(0);
        }
        if (percentile >= 100) {
            return sortedValues.get(sortedValues.size() - 1);
        }
        int index = (int) Math.ceil((percentile / 100.0) * sortedValues.size()) - 1;
        index = Math.max(0, Math.min(index, sortedValues.size() - 1));
        return sortedValues.get(index);
    }

    private double calculateThroughput(PerformanceExecution execution, long totalRequests) {
        if (execution.getExecutionStartedAt() == null || execution.getExecutionEndedAt() == null || totalRequests == 0) {
            return 0.0;
        }
        long millis = Duration.between(execution.getExecutionStartedAt(), execution.getExecutionEndedAt()).toMillis();
        if (millis <= 0) {
            return 0.0;
        }
        return round((totalRequests * 1000.0) / millis, 2);
    }

    private String detectFailureType(String errorMessage) {
        if (errorMessage == null || errorMessage.isBlank()) {
            return "unknown";
        }
        String lower = errorMessage.toLowerCase(Locale.ROOT);
        if (lower.contains("timeout") || lower.contains("timed out")) {
            return "timeout";
        }
        if (lower.contains("connection") || lower.contains("connect") || lower.contains("refused")) {
            return "connection";
        }
        if (lower.contains("assert") || lower.contains("validation") || lower.contains("expected")) {
            return "assertion";
        }
        if (lower.contains("ssl") || lower.contains("certificate")) {
            return "ssl";
        }
        return "other";
    }

    private String buildComparisonSummary(Long avgDelta, Double errorRateDelta, Double throughputDelta) {
        StringBuilder sb = new StringBuilder();
        if (avgDelta != null) {
            if (avgDelta < 0) {
                sb.append("Mejora en latencia promedio. ");
            } else if (avgDelta > 0) {
                sb.append("Degradacion en latencia promedio. ");
            }
        }
        if (errorRateDelta != null) {
            if (errorRateDelta < 0) {
                sb.append("Mejora en tasa de error. ");
            } else if (errorRateDelta > 0) {
                sb.append("Degradacion en tasa de error. ");
            }
        }
        if (throughputDelta != null) {
            if (throughputDelta > 0) {
                sb.append("Mejora en throughput.");
            } else if (throughputDelta < 0) {
                sb.append("Disminucion de throughput.");
            }
        }
        if (sb.length() == 0) {
            return "Sin cambios relevantes.";
        }
        return sb.toString().trim();
    }

    private Long delta(Long current, Long reference) {
        if (current == null || reference == null) {
            return null;
        }
        return current - reference;
    }

    private Double delta(Double current, Double reference) {
        if (current == null || reference == null) {
            return null;
        }
        return round(current - reference, 2);
    }

    private double round(double value, int decimals) {
        double factor = Math.pow(10, decimals);
        return Math.round(value * factor) / factor;
    }

    private String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuote = value.contains(",") || value.contains("\"") || value.contains("\n");
        String escaped = value.replace("\"", "\"\"");
        return needsQuote ? "\"" + escaped + "\"" : escaped;
    }

    private byte[] buildSimplePdf(List<String> lines) {
        StringBuilder content = new StringBuilder();
        content.append("BT\n/F1 10 Tf\n50 780 Td\n");
        for (int i = 0; i < lines.size(); i++) {
            String line = sanitizePdfText(lines.get(i));
            if (i > 0) {
                content.append("0 -14 Td\n");
            }
            content.append("(").append(line).append(") Tj\n");
        }
        content.append("ET\n");

        String stream = content.toString();
        String obj1 = "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n";
        String obj2 = "2 0 obj\n<< /Type /Pages /Count 1 /Kids [3 0 R] >>\nendobj\n";
        String obj3 = "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Resources << /Font << /F1 5 0 R >> >> /Contents 4 0 R >>\nendobj\n";
        String obj4 = "4 0 obj\n<< /Length " + stream.getBytes(StandardCharsets.US_ASCII).length + " >>\nstream\n" + stream + "endstream\nendobj\n";
        String obj5 = "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>\nendobj\n";

        List<String> objects = List.of(obj1, obj2, obj3, obj4, obj5);

        StringBuilder pdf = new StringBuilder();
        pdf.append("%PDF-1.4\n");

        List<Integer> offsets = new ArrayList<>();
        for (String obj : objects) {
            offsets.add(pdf.toString().getBytes(StandardCharsets.US_ASCII).length);
            pdf.append(obj);
        }

        int xrefOffset = pdf.toString().getBytes(StandardCharsets.US_ASCII).length;
        pdf.append("xref\n0 ").append(objects.size() + 1).append("\n");
        pdf.append("0000000000 65535 f \n");
        for (Integer off : offsets) {
            pdf.append(String.format(Locale.ROOT, "%010d 00000 n \n", off));
        }

        pdf.append("trailer\n<< /Size ").append(objects.size() + 1).append(" /Root 1 0 R >>\n");
        pdf.append("startxref\n").append(xrefOffset).append("\n%%EOF");

        return pdf.toString().getBytes(StandardCharsets.US_ASCII);
    }

    private String sanitizePdfText(String text) {
        if (text == null) {
            return "";
        }
        String escaped = text
            .replace("\\", "\\\\")
            .replace("(", "\\(")
            .replace(")", "\\)");
        StringBuilder ascii = new StringBuilder();
        for (int i = 0; i < escaped.length(); i++) {
            char c = escaped.charAt(i);
            ascii.append(c <= 126 ? c : ' ');
        }
        return ascii.toString();
    }
}
