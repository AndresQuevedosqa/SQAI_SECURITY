package com.performance.scriptsPerformance.engine;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.performance.scriptsPerformance.entity.PerformanceExecution;
import com.performance.scriptsPerformance.entity.PerformanceExecutionResult;
import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.performance.scriptsPerformance.entity.PerformanceScriptAssertion;
import com.performance.scriptsPerformance.entity.PerformanceScriptExtractor;
import com.performance.scriptsPerformance.entity.PerformanceScriptStep;
import com.performance.scriptsPerformance.entity.PerformanceScriptVariable;
import com.performance.scriptsPerformance.enums.ExecutionStatus;
import com.performance.scriptsPerformance.repository.PerformanceExecutionRepository;
import com.performance.scriptsPerformance.repository.PerformanceExecutionResultRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptAssertionRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptExtractorRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptVariableRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.regex.Pattern;

import java.util.HashMap;
/**
 * Motor remoto de JMeter.
 *
 * Flujo:
 * 1) startExecution: envia payload al motor remoto y marca EJECUTANDO
 * 2) polling asincrono a endpoint status
 * 3) cuando termina, persiste metricas y resultados en DB
 * 4) cancelExecution: llama endpoint cancel y marca FALLIDA
 */
@Slf4j
@Component("jmeterEngine")
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "performance.engine.remote", name = "enabled", havingValue = "true")
public class JMeterRemoteEngine implements PerformanceEngine {

    private static final Pattern UNRESOLVED_VARIABLE_PATTERN = Pattern.compile("\\$\\{[^}]+}|\\{\\{[^}]+}}");
    private static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();

    private final PerformanceExecutionRepository executionRepository;
    private final PerformanceExecutionResultRepository executionResultRepository;
    private final PerformanceScriptStepRepository stepRepository;
    private final PerformanceScriptAssertionRepository assertionRepository;
    private final PerformanceScriptExtractorRepository extractorRepository;
    private final PerformanceScriptVariableRepository variableRepository;

    @Value("${performance.engine.remote.base-url:http://localhost:8089}")
    private String baseUrl;

    @Value("${performance.engine.remote.start-path:/api/engine/executions}")
    private String startPath;

    @Value("${performance.engine.remote.status-path:/api/engine/executions/%s}")
    private String statusPath;

    @Value("${performance.engine.remote.cancel-path:/api/engine/executions/%s/cancel}")
    private String cancelPath;

    @Value("${performance.engine.remote.health-path:/actuator/health}")
    private String healthPath;

    @Value("${performance.engine.remote.poll-interval-ms:3000}")
    private long pollIntervalMs;

    @Value("${performance.engine.remote.max-polls:300}")
    private int maxPolls;

    @Value("${performance.engine.remote.connect-timeout-ms:3000}")
    private int connectTimeoutMs;

    @Value("${performance.engine.remote.read-timeout-ms:5000}")
    private int readTimeoutMs;

    private final Map<String, String> localToRemoteExecution = new ConcurrentHashMap<>();

    @Override
    public void startExecution(PerformanceScript script, PerformanceExecution execution, String executionMode) {
        startExecution(script, execution, executionMode, null);
    }

    @Override
    public void startExecution(PerformanceScript script, PerformanceExecution execution, String executionMode, String stepId) {
        RestTemplate rest = restTemplate();

        execution.setStatus(ExecutionStatus.EJECUTANDO);
        execution.setExecutionStartedAt(LocalDateTime.now());
        executionRepository.save(execution);

        List<PerformanceScriptStep> steps = stepRepository.findEnabledStepsByScriptId(
            script.getOrganizationId(),
            script.getId()
        );
        if (stepId != null && !stepId.isBlank()) {
            steps = steps.stream()
                .filter(step -> stepId.equals(step.getId()))
                .toList();
            if (steps.isEmpty()) {
                throw new IllegalArgumentException("Step no encontrado o no habilitado para el script: " + stepId);
            }
        }
        List<PerformanceScriptAssertion> assertions = assertionRepository.findByScriptId(script.getId());
        List<PerformanceScriptExtractor> extractors = extractorRepository.findByScriptId(script.getId());
        Map<String, String> variableValues = loadVariableMap(script.getId(), script.getOrganizationId());

        Map<String, List<PerformanceScriptAssertion>> assertionsByStep = assertions.stream()
            .filter(a -> a.getSourceStepId() != null)
            .collect(Collectors.groupingBy(PerformanceScriptAssertion::getSourceStepId));

        Map<String, List<PerformanceScriptExtractor>> extractorsByStep = extractors.stream()
            .filter(e -> e.getSourceStepId() != null)
            .collect(Collectors.groupingBy(PerformanceScriptExtractor::getSourceStepId));

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("localExecutionId", execution.getId());
        payload.put("organizationId", execution.getOrganizationId());
        payload.put("scriptId", script.getId());
        payload.put("executionMode", executionMode);
        payload.put("name", script.getName());
        payload.put("baseUrl", resolveVariables(script.getUrl(), variableValues));
        payload.put("steps", steps.stream()
            .map(step -> toStepPayload(step, assertionsByStep, extractorsByStep, variableValues))
            .toList());

        try {
            String endpoint = normalize(baseUrl) + startPath;
            ResponseEntity<Map> response = rest.postForEntity(endpoint, payload, Map.class);
            Map<String, Object> body = response.getBody();
            String remoteExecutionId = body != null && body.get("executionId") != null
                ? String.valueOf(body.get("executionId"))
                : execution.getId();

            localToRemoteExecution.put(execution.getId(), remoteExecutionId);

            log.info("[JMeterRemoteEngine] ejecucion {} enviada al motor remoto {}", execution.getId(), remoteExecutionId);
            
            // BLOQUEANTE: esperar síncronamente a que la ejecución remota complete
            pollRemoteStatusSynchronous(execution.getId(), remoteExecutionId);
            log.info("[JMeterRemoteEngine] ejecucion {} completada sincronamente", execution.getId());
        } catch (Exception e) {
            execution.setStatus(ExecutionStatus.FALLIDA);
            execution.setExecutionEndedAt(LocalDateTime.now());
            executionRepository.save(execution);
            log.error("[JMeterRemoteEngine] fallo al iniciar ejecucion remota {}: {}", execution.getId(), e.getMessage(), e);
            throw new RuntimeException("No se pudo iniciar ejecucion en motor remoto", e);
        }
    }

    @Override
    public void cancelExecution(String executionId) {
        RestTemplate rest = restTemplate();
        String remoteId = localToRemoteExecution.getOrDefault(executionId, executionId);

        try {
            String endpoint = normalize(baseUrl) + String.format(Locale.ROOT, cancelPath, remoteId);
            rest.exchange(endpoint, HttpMethod.POST, HttpEntity.EMPTY, Void.class);
        } catch (Exception e) {
            log.warn("[JMeterRemoteEngine] cancel remoto fallo para {}: {}", remoteId, e.getMessage());
        }

        executionRepository.findActiveById(executionId).ifPresent(execution -> {
            execution.setStatus(ExecutionStatus.FALLIDA);
            execution.setExecutionEndedAt(LocalDateTime.now());
            executionRepository.save(execution);
        });
    }

    @Override
    public boolean isAvailable() {
        RestTemplate rest = restTemplate();
        try {
            String endpoint = normalize(baseUrl) + healthPath;
            ResponseEntity<String> response = rest.getForEntity(endpoint, String.class);
            return response.getStatusCode().is2xxSuccessful();
        } catch (Exception e) {
            log.warn("[JMeterRemoteEngine] healthcheck no disponible: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Polling síncrono (bloqueante) para esperar a que la ejecución remota complete.
     * Se ejecuta en el mismo thread, bloqueando hasta que el estado sea COMPLETADA, FALLIDA o CANCELADA.
     * Este método reemplaza al async pollRemoteStatus para garantizar ejecución síncrona.
     */
    private void pollRemoteStatusSynchronous(String localExecutionId, String remoteExecutionId) {
        RestTemplate rest = restTemplate();
        log.info("[JMeterRemoteEngine] iniciando polling sincrónico para {} / {}", localExecutionId, remoteExecutionId);

        for (int i = 0; i < maxPolls; i++) {
            try {
                String endpoint = normalize(baseUrl) + String.format(Locale.ROOT, statusPath, remoteExecutionId);
                ResponseEntity<Map> response = rest.getForEntity(endpoint, Map.class);
                Map<String, Object> body = response.getBody();
                if (body == null) {
                    log.debug("[JMeterRemoteEngine] respuesta vacía en poll {}/{}", i + 1, maxPolls);
                    sleepPoll();
                    continue;
                }

                String status = String.valueOf(body.getOrDefault("status", "RUNNING"));
                log.debug("[JMeterRemoteEngine] poll {}/{} para {} → status: {}", i + 1, maxPolls, remoteExecutionId, status);

                if ("COMPLETED".equalsIgnoreCase(status) || "FAILED".equalsIgnoreCase(status) || "CANCELED".equalsIgnoreCase(status)) {
                    log.info("[JMeterRemoteEngine] ejecución {} terminada con status {}", remoteExecutionId, status);
                    finalizeExecution(localExecutionId, body);
                    return;
                }

                updateExecutionProgress(localExecutionId, body);
                sleepPoll();
            } catch (Exception e) {
                log.warn("[JMeterRemoteEngine] poll {} falló para {}: {}", i + 1, remoteExecutionId, e.getMessage());
                sleepPoll();
            }
        }

        log.error("[JMeterRemoteEngine] timeout esperando ejecución {} después de {} polls", remoteExecutionId, maxPolls);
        executionRepository.findActiveById(localExecutionId).ifPresent(execution -> {
            execution.setStatus(ExecutionStatus.FALLIDA);
            execution.setExecutionEndedAt(LocalDateTime.now());
            executionRepository.save(execution);
        });
    }

    private void finalizeExecution(String localExecutionId, Map<String, Object> payload) {
        executionRepository.findActiveById(localExecutionId).ifPresent(execution -> {
            String status = String.valueOf(payload.getOrDefault("status", "FAILED"));

            execution.setStatus("COMPLETED".equalsIgnoreCase(status) ? ExecutionStatus.COMPLETADA : ExecutionStatus.FALLIDA);
            execution.setExecutionEndedAt(LocalDateTime.now());
            execution.setTotalRequests(toLong(payload.get("totalRequests")));
            execution.setTotalErrors(toLong(payload.get("totalErrors")));
            execution.setAvgResponseTimeMs(toLong(payload.get("avgResponseTimeMs")));
            execution.setP95ResponseTimeMs(toLong(payload.get("p95ResponseTimeMs")));
            execution.setP99ResponseTimeMs(toLong(payload.get("p99ResponseTimeMs")));
            executionRepository.save(execution);

            persistExecutionResults(execution, payload.get("results"));
        });
    }

    private void updateExecutionProgress(String localExecutionId, Map<String, Object> payload) {
        executionRepository.findActiveById(localExecutionId).ifPresent(execution -> {
            Long totalRequests = toLong(payload.get("totalRequests"));
            Long totalErrors = toLong(payload.get("totalErrors"));
            Long avg = toLong(payload.get("avgResponseTimeMs"));

            if (totalRequests != null) {
                execution.setTotalRequests(totalRequests);
            }
            if (totalErrors != null) {
                execution.setTotalErrors(totalErrors);
            }
            if (avg != null) {
                execution.setAvgResponseTimeMs(avg);
            }

            executionRepository.save(execution);
        });
    }

    private void persistExecutionResults(PerformanceExecution execution, Object rawResults) {
        if (!(rawResults instanceof List<?> list) || list.isEmpty()) {
            return;
        }

        List<PerformanceExecutionResult> entities = new ArrayList<>();
        int fallbackOrder = 1;

        for (Object item : list) {
            if (!(item instanceof Map<?, ?> rawMap)) {
                continue;
            }

            Map<String, Object> map = castToStringObjectMap(rawMap);

            Integer stepOrder = toInt(map.get("stepOrder"));
            if (stepOrder == null) {
                stepOrder = fallbackOrder;
            }

            PerformanceExecutionResult result = PerformanceExecutionResult.builder()
                .id(UUID.randomUUID().toString())
                .executionId(execution.getId())
                .organizationId(execution.getOrganizationId())
                .stepId(String.valueOf(map.getOrDefault("stepId", "n/a")))
                .stepOrder(stepOrder)
                .requestMethod(String.valueOf(map.getOrDefault("method", "GET")))
                .requestUrl(String.valueOf(map.getOrDefault("url", "/")))
                .responseStatusCode(toInt(map.get("statusCode")))
                .responseTimeMs(toLong(map.get("responseTimeMs")))
                .responseHeadersJson(toJsonSafe(map.get("responseHeaders")))
                .responseBody(buildResponseBodyWithAssertionValues(map))
                .assertionResultsJson(toJsonSafe(map.get("assertions")))
                .resolvedVariablesJson(toJsonSafe(map.get("resolvedVariables")))
                .resolvedExtractorsJson(toJsonSafe(map.get("resolvedExtractors")))
                .isSuccess(toBoolean(map.get("success")))
                .errorMessage(map.get("errorMessage") != null ? String.valueOf(map.get("errorMessage")) : null)
                .build();

            entities.add(result);
            fallbackOrder++;
        }

        if (!entities.isEmpty()) {
            executionResultRepository.saveAll(entities);
        }
    }

    private Map<String, Object> toStepPayload(PerformanceScriptStep s,
                                              Map<String, List<PerformanceScriptAssertion>> assertionsByStep,
                                              Map<String, List<PerformanceScriptExtractor>> extractorsByStep,
                                              Map<String, String> variableValues) {
        Map<String, Object> step = new LinkedHashMap<>();
        step.put("stepOrder", s.getStepOrder());
        step.put("stepId", s.getId());
        step.put("name", s.getName());
        step.put("method", s.getMethod());
        String resolvedPath = resolveVariables(s.getPath(), variableValues);
        String resolvedHeadersJson = resolveVariables(s.getHeadersJson(), variableValues);
        String resolvedQueryParamsJson = resolveVariables(s.getQueryParamsJson(), variableValues);
        String resolvedBody = resolveVariables(s.getBody(), variableValues);

        step.put("path", resolvedPath);
        step.put("headersJson", resolvedHeadersJson);
        step.put("queryParamsJson", resolvedQueryParamsJson);
        step.put("bodyType", s.getBodyType());
        step.put("body", resolvedBody);
        step.put("assertions", toAssertionPayload(assertionsByStep.get(s.getId())));
        step.put("extractors", toExtractorPayload(extractorsByStep.get(s.getId())));

        if (hasUnresolvedVariables(resolvedPath)
            || hasUnresolvedVariables(resolvedHeadersJson)
            || hasUnresolvedVariables(resolvedQueryParamsJson)
            || hasUnresolvedVariables(resolvedBody)) {
            log.warn("[JMeterRemoteEngine] step {} contiene placeholders sin resolver", s.getId());
        }

        return step;
    }

    private Map<String, String> loadVariableMap(String scriptId, String organizationId) {
        Map<String, String> map = new LinkedHashMap<>();
        List<PerformanceScriptVariable> variables = variableRepository
            .findByScriptIdAndOrganizationIdOrderByCreatedAtAsc(scriptId, organizationId);
        for (PerformanceScriptVariable variable : variables) {
            if (variable.getKey() == null || variable.getKey().isBlank()) {
                continue;
            }
            if (variable.getValue() == null) {
                continue;
            }
            map.put(variable.getKey(), variable.getValue());
        }
        return map;
    }

    private String resolveVariables(String template, Map<String, String> variables) {
        if (template == null || template.isBlank() || variables == null || variables.isEmpty()) {
            return template;
        }
        String result = template;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            String key = entry.getKey();
            String value = entry.getValue();
            if (key == null || key.isBlank() || value == null) {
                continue;
            }
            result = result.replace("${" + key + "}", value);
            result = result.replace("{{" + key + "}}", value);
        }
        return result;
    }

    private boolean hasUnresolvedVariables(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        return UNRESOLVED_VARIABLE_PATTERN.matcher(value).find();
    }

    private List<Map<String, Object>> toAssertionPayload(List<PerformanceScriptAssertion> assertions) {
        if (assertions == null || assertions.isEmpty()) {
            return List.of();
        }

        record AssertionGroup(String id,
                              String name,
                              String assertionType,
                              String expression,
                              String comparator,
                              Set<String> expectedValues) {
        }

        Map<String, AssertionGroup> grouped = new LinkedHashMap<>();
        for (PerformanceScriptAssertion assertion : assertions) {
            String assertionType = assertion.getAssertionType();
            String expression = assertion.getExpression();
            String comparator = assertion.getComparator();
            String expectedValue = firstNonBlank(assertion.getExpectedValue(), assertion.getExpression());

            String key = String.join("::",
                firstNonBlank(assertionType, "TEXT_RESPONSE").trim().toUpperCase(Locale.ROOT),
                firstNonBlank(expression, "").trim().toLowerCase(Locale.ROOT),
                firstNonBlank(comparator, "equals").trim().toLowerCase(Locale.ROOT));

            AssertionGroup current = grouped.get(key);
            if (current == null) {
                Set<String> expectedValues = new LinkedHashSet<>();
                if (expectedValue != null && !expectedValue.isBlank()) {
                    expectedValues.add(expectedValue.trim());
                }
                grouped.put(key, new AssertionGroup(
                    assertion.getId(),
                    assertion.getName(),
                    assertionType,
                    expression,
                    comparator,
                    expectedValues));
                continue;
            }

            if (expectedValue != null && !expectedValue.isBlank()) {
                current.expectedValues().add(expectedValue.trim());
            }
        }

        return grouped.values().stream().map(group -> {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("id", group.id());
            payload.put("name", group.name());
            payload.put("assertionType", group.assertionType());
            payload.put("expression", group.expression());

            List<String> expectedValues = new ArrayList<>(group.expectedValues());
            payload.put("expectedValue", String.join("|", expectedValues));
            payload.put("comparator", expectedValues.size() > 1 ? "or" : firstNonBlank(group.comparator(), "equals"));
            return payload;
        }).toList();
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.isBlank()) {
                return value;
            }
        }
        return null;
    }

    private List<Map<String, Object>> toExtractorPayload(List<PerformanceScriptExtractor> extractors) {
        if (extractors == null || extractors.isEmpty()) {
            return List.of();
        }
        return extractors.stream().map(extractor -> {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("id", extractor.getId());
            payload.put("name", extractor.getName());
            payload.put("extractorType", extractor.getExtractorType());
            payload.put("expression", extractor.getExpression());
            payload.put("targetVariableName", extractor.getTargetVariableName());
            return payload;
        }).toList();
    }

    private RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        return new RestTemplate(factory);
    }

    private void sleepPoll() {
        try {
            Thread.sleep(pollIntervalMs);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    private String normalize(String url) {
        if (url == null) {
            return "";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private Long toLong(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (Exception e) {
            return null;
        }
    }

    private Integer toInt(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Number n) {
            return n.intValue();
        }
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (Exception e) {
            return null;
        }
    }

    private Boolean toBoolean(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean b) {
            return b;
        }
        return "true".equalsIgnoreCase(String.valueOf(value));
    }

    private String toJsonSafe(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof String s) {
            return s;
        }
        return String.valueOf(value);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> castToStringObjectMap(Map<?, ?> map) {
        Map<String, Object> result = new HashMap<>();
        for (Map.Entry<?, ?> e : map.entrySet()) {
            result.put(String.valueOf(e.getKey()), e.getValue());
        }
        return result;
    }
    private String buildResponseBodyWithAssertionValues(Map<String, Object> resultMap) {
        String originalBody = resultMap.get("responseBody") != null ? String.valueOf(resultMap.get("responseBody")) : null;
        Object assertionsObj = resultMap.get("assertions");
        if (assertionsObj == null) {
            return originalBody;
        }
        try {
            JsonNode originalNode;
            if (originalBody == null || originalBody.isBlank()) {
                originalNode = OBJECT_MAPPER.createObjectNode();
            } else {
                JsonNode parsed = OBJECT_MAPPER.readTree(originalBody);
                originalNode = parsed != null && parsed.isObject() ? parsed : OBJECT_MAPPER.createObjectNode();
            }

            if (assertionsObj instanceof List<?> assertionsList) {
                ObjectNode mergedBody = originalNode.deepCopy();
                ArrayNode assertionValues = OBJECT_MAPPER.createArrayNode();
                for (Object assertion : assertionsList) {
                    if (!(assertion instanceof Map<?, ?> assertionMap)) {
                        continue;
                    }
                    Object expectedValue = assertionMap.get("expectedValue");
                    if (expectedValue != null) {
                        assertionValues.add(OBJECT_MAPPER.valueToTree(expectedValue));
                    }
                }
                mergedBody.set("_assertionValues", assertionValues);
                return OBJECT_MAPPER.writeValueAsString(mergedBody);
            }
        } catch (Exception e) {
            log.warn("[JMeterRemoteEngine] Error construir response body: {}", e.getMessage());
        }
        return originalBody;
    }
}
