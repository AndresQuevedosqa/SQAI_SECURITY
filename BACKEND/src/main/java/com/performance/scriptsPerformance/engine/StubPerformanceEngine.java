package com.performance.scriptsPerformance.engine;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import javax.net.ssl.SSLException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Implementación stub del motor de performance.
 * Usada en desarrollo/test cuando no hay motor real configurado.
 * En producción, se reemplaza por JMeterEngine u otro motor real.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnMissingBean(name = "jmeterEngine")
public class StubPerformanceEngine implements PerformanceEngine {

    private static final Pattern UNRESOLVED_VARIABLE_PATTERN = Pattern.compile("\\$\\{[^}]+}|\\{\\{[^}]+}}", Pattern.CASE_INSENSITIVE);

    private final PerformanceExecutionRepository executionRepository;
    private final PerformanceExecutionResultRepository executionResultRepository;
    private final PerformanceScriptStepRepository stepRepository;
    private final PerformanceScriptAssertionRepository assertionRepository;
    private final PerformanceScriptExtractorRepository extractorRepository;
    private final PerformanceScriptVariableRepository variableRepository;
    private final ObjectMapper objectMapper;

    @Override
    public void startExecution(PerformanceScript script, PerformanceExecution execution, String executionMode) {
        startExecution(script, execution, executionMode, null);
    }

    @Override
    public void startExecution(PerformanceScript script,
                               PerformanceExecution execution,
                               String executionMode,
                               String stepId) {
        log.info("[LOCAL-ENGINE] Iniciando ejecución {} para script {} en modo {}",
            execution.getId(), script.getId(), executionMode);

        execution.setStatus(ExecutionStatus.EJECUTANDO);
        execution.setExecutionStartedAt(LocalDateTime.now());
        executionRepository.save(execution);

        List<PerformanceScriptStep> steps = stepRepository.findEnabledStepsByScriptId(
            script.getOrganizationId(),
            script.getId()
        );

        if (stepId != null && !stepId.isBlank()) {
            steps = steps.stream().filter(step -> stepId.equals(step.getId())).toList();
        }

        if (steps.isEmpty()) {
            execution.setStatus(ExecutionStatus.FALLIDA);
            execution.setExecutionEndedAt(LocalDateTime.now());
            execution.setTotalRequests(0L);
            execution.setTotalErrors(1L);
            executionRepository.save(execution);
            throw new IllegalArgumentException("No hay steps habilitados para ejecutar");
        }

        RestTemplate restTemplate = restTemplate();
        List<PerformanceExecutionResult> results = new ArrayList<>();
        long totalErrors = 0L;
        long totalTime = 0L;

        // Punto 2: cargar variables del script para resolver placeholders
        Map<String, String> variableValues = loadVariableMap(script.getId(), execution.getOrganizationId());

        for (PerformanceScriptStep step : steps) {
            long startedAt = System.currentTimeMillis();
            Integer statusCode = null;
            String responseBody = null;
            String responseHeaders = null;
            String errorMessage = null;
            String assertionResultsJson = null;
            boolean stepErrorCounted = false;
            List<PerformanceScriptAssertion> assertions = assertionRepository.findBySourceStepId(step.getId());
            List<PerformanceScriptExtractor> extractors = extractorRepository.findBySourceStepId(step.getId());

            // Punto 2: resolver variables en URL
            String rawUrl = resolveRequestUrl(script.getUrl(), step.getPath());
            String requestUrl = resolveVariables(rawUrl, variableValues);
            String method = normalizeHttpMethod(step.getMethod());

            if (hasUnresolvedVariables(requestUrl)) {
                statusCode = 500;
                errorMessage = "Variables sin resolver en URL: " + requestUrl;
                totalErrors++;
                stepErrorCounted = true;
            } else {
                String resolvedHeadersJson = resolveVariables(step.getHeadersJson(), variableValues);
                String resolvedBody = resolveVariables(step.getBody(), variableValues);
                String normalizedBody = canonicalizeJsonBody(step.getBodyType(), normalizeRequestBody(resolvedBody));

                try {
                    HttpHeaders headers = buildHeaders(resolvedHeadersJson, step.getBodyType(), normalizedBody, method);
                    HttpEntity<String> requestEntity = new HttpEntity<>(normalizedBody, headers);
                    ResponseEntity<String> response = restTemplate.exchange(
                        sanitizeUrlForRestTemplate(requestUrl),
                        HttpMethod.valueOf(method),
                        requestEntity,
                        String.class
                    );

                    statusCode = response.getStatusCode().value();
                    responseBody = response.getBody();
                    responseHeaders = toJsonSafe(response.getHeaders().toSingleValueMap());

                    // Punto 3: extraer token auth del body si corresponde
                    extractAndStoreToken(responseBody, variableValues);

                } catch (HttpStatusCodeException ex) {
                    if (ex.getStatusCode().value() == 418 && shouldRetryTeapot(method, step.getBodyType(), normalizedBody)) {
                        try {
                            ResponseEntity<String> retryResponse = executeTeapotSafeRetry(
                                restTemplate,
                                requestUrl,
                                method,
                                resolvedHeadersJson,
                                normalizedBody
                            );
                            statusCode = retryResponse.getStatusCode().value();
                            responseBody = retryResponse.getBody();
                            responseHeaders = toJsonSafe(retryResponse.getHeaders().toSingleValueMap());
                            errorMessage = null;
                            extractAndStoreToken(responseBody, variableValues);
                            log.warn("[LOCAL-ENGINE] HTTP 418 recuperado con retry seguro en step {}", step.getId());
                        } catch (HttpStatusCodeException retryEx) {
                            statusCode = retryEx.getStatusCode().value();
                            responseBody = retryEx.getResponseBodyAsString();
                            responseHeaders = toJsonSafe(retryEx.getResponseHeaders() != null
                                ? retryEx.getResponseHeaders().toSingleValueMap()
                                : Map.of());
                            errorMessage = retryEx.getMessage();
                            totalErrors++;
                            stepErrorCounted = true;
                        } catch (Exception retryEx) {
                            statusCode = resolveTransportErrorStatusCode(retryEx);
                            errorMessage = retryEx.getMessage();
                            totalErrors++;
                            stepErrorCounted = true;
                        }
                    } else {
                        statusCode = ex.getStatusCode().value();
                        responseBody = ex.getResponseBodyAsString();
                        responseHeaders = toJsonSafe(ex.getResponseHeaders() != null
                            ? ex.getResponseHeaders().toSingleValueMap()
                            : Map.of());
                        errorMessage = ex.getMessage();
                        totalErrors++;
                        stepErrorCounted = true;
                    }
                } catch (Exception ex) {
                    statusCode = resolveTransportErrorStatusCode(ex);
                    errorMessage = ex.getMessage();
                    totalErrors++;
                    stepErrorCounted = true;
                }

                // Actualiza variables de ejecución a partir de extractores del step recién ejecutado.
                if (statusCode != null) {
                    applyExtractors(extractors, responseBody, responseHeaders, statusCode, variableValues);
                }
            }

            long responseTime = System.currentTimeMillis() - startedAt;
            totalTime += responseTime;

            AssertionEvaluation assertionEvaluation = evaluateAssertions(assertions, statusCode, responseTime, responseBody);
            assertionResultsJson = assertionEvaluation.resultsJson();
            if (!assertionEvaluation.passed()) {
                errorMessage = appendMessage(errorMessage, assertionEvaluation.failureMessage());
            }

            boolean success = statusCode != null
                && statusCode >= 200
                && statusCode < 400
                && errorMessage == null
                && assertionEvaluation.passed();

            if (!success && !stepErrorCounted) {
                totalErrors++;
                stepErrorCounted = true;
            }

            PerformanceExecutionResult result = PerformanceExecutionResult.builder()
                .id(UUID.randomUUID().toString())
                .executionId(execution.getId())
                .organizationId(execution.getOrganizationId())
                .stepId(step.getId())
                .stepOrder(step.getStepOrder())
                .requestMethod(method)
                .requestUrl(requestUrl)
                .responseStatusCode(statusCode)
                .responseTimeMs(responseTime)
                .responseHeadersJson(responseHeaders)
                .responseBody(responseBody)
                .assertionResultsJson(assertionResultsJson)
                .isSuccess(success)
                .errorMessage(errorMessage)
                .build();

            results.add(result);
        }

        executionResultRepository.saveAll(results);

        execution.setTotalRequests((long) steps.size());
        execution.setTotalErrors(totalErrors);
        execution.setAvgResponseTimeMs(steps.isEmpty() ? 0L : totalTime / steps.size());
        execution.setStatus(totalErrors > 0 ? ExecutionStatus.FALLIDA : ExecutionStatus.COMPLETADA);
        execution.setExecutionEndedAt(LocalDateTime.now());
        executionRepository.save(execution);

        log.info("[LOCAL-ENGINE] Ejecución {} finalizada. requests={}, errores={}, status={}",
            execution.getId(), steps.size(), totalErrors, execution.getStatus());
    }

    @Override
    public void cancelExecution(String executionId) {
        log.info("[LOCAL-ENGINE] Cancelando ejecución {}", executionId);
        executionRepository.findActiveById(executionId).ifPresent(execution -> {
            execution.setStatus(ExecutionStatus.FALLIDA);
            execution.setExecutionEndedAt(LocalDateTime.now());
            executionRepository.save(execution);
        });
    }

    @Override
    public boolean isAvailable() {
        return true;
    }

    private RestTemplate restTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(120000);
        return new RestTemplate(factory);
    }

    private HttpHeaders buildHeaders(String headersJson, String bodyType, String body, String method) {
        HttpHeaders headers = new HttpHeaders();
        if (headersJson != null && !headersJson.isBlank()) {
            try {
                Map<String, Object> map = objectMapper.readValue(headersJson, new TypeReference<Map<String, Object>>() {});
                map.forEach((key, value) -> {
                    if (key != null && value != null) {
                        headers.add(key, String.valueOf(value));
                    }
                });
            } catch (Exception ex) {
                log.warn("[LOCAL-ENGINE] No se pudieron parsear headers_json: {}", ex.getMessage());
            }
        }

        boolean hasBody = body != null && !body.isBlank();
        boolean methodUsuallyWithBody = "POST".equals(method) || "PUT".equals(method) || "PATCH".equals(method);
        boolean isJsonByBodyType = bodyType != null && bodyType.equalsIgnoreCase("json");
        boolean isJsonByPayload = looksLikeJson(body);

        if (hasBody && methodUsuallyWithBody && !headers.containsKey(HttpHeaders.CONTENT_TYPE) && (isJsonByBodyType || isJsonByPayload)) {
            headers.add(HttpHeaders.CONTENT_TYPE, "application/json");
        }

        if (!headers.containsKey(HttpHeaders.ACCEPT)) {
            headers.add(HttpHeaders.ACCEPT, "application/json, */*");
        }

        return headers;
    }

    private String resolveRequestUrl(String baseUrl, String path) {
        if (path == null || path.isBlank()) {
            return normalizeUrl(baseUrl);
        }
        String trimmedPath = path.trim();
        if (trimmedPath.startsWith("http://") || trimmedPath.startsWith("https://")) {
            return trimmedPath;
        }
        String normalizedBase = normalizeUrl(baseUrl);
        if (normalizedBase.isBlank()) {
            return trimmedPath;
        }
        if (normalizedBase.endsWith("/") && trimmedPath.startsWith("/")) {
            return normalizedBase + trimmedPath.substring(1);
        }
        if (!normalizedBase.endsWith("/") && !trimmedPath.startsWith("/")) {
            return normalizedBase + "/" + trimmedPath;
        }
        return normalizedBase + trimmedPath;
    }

    private String normalizeUrl(String value) {
        return value == null ? "" : value.trim();
    }

    private boolean hasUnresolvedVariables(String value) {
        if (value == null || value.isBlank()) {
            return false;
        }
        return UNRESOLVED_VARIABLE_PATTERN.matcher(value).find();
    }

    private String sanitizeUrlForRestTemplate(String url) {
        if (url == null) {
            return "";
        }
        // Evita que RestTemplate interprete {var} como variables de template
        return url.replace("{", "%7B").replace("}", "%7D");
    }

    private int resolveTransportErrorStatusCode(Throwable throwable) {
        Throwable root = throwable;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }

        if (root instanceof UnknownHostException) {
            return 502;
        }
        if (root instanceof ConnectException) {
            return 503;
        }
        if (root instanceof SocketTimeoutException) {
            return 504;
        }
        if (root instanceof SSLException) {
            return 525;
        }
        return 500;
    }

    private String normalizeHttpMethod(String value) {
        if (value == null || value.isBlank()) {
            return "GET";
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS" -> normalized;
            default -> "GET";
        };
    }

    private boolean looksLikeJson(String value) {
        if (value == null) {
            return false;
        }
        String trimmed = value.trim();
        return (trimmed.startsWith("{") && trimmed.endsWith("}"))
            || (trimmed.startsWith("[") && trimmed.endsWith("]"));
    }

    private String normalizeRequestBody(String body) {
        if (body == null || body.isBlank()) {
            return body;
        }

        String trimmed = body.trim();

        // Caso común cuando el body quedó doble serializado: "{\"username\":\"admin\"}"
        if (trimmed.startsWith("\"") && trimmed.endsWith("\"")) {
            try {
                String unwrapped = objectMapper.readValue(trimmed, String.class);
                if (looksLikeJson(unwrapped)) {
                    return unwrapped;
                }
            } catch (Exception ignored) {
                // Si no se puede deserializar como String JSON, enviar body original.
            }
        }

        return body;
    }

    private String canonicalizeJsonBody(String bodyType, String body) {
        if (body == null || body.isBlank()) {
            return body;
        }

        boolean jsonBody = (bodyType != null && bodyType.equalsIgnoreCase("json")) || looksLikeJson(body);
        if (!jsonBody) {
            return body;
        }

        try {
            JsonNode node = objectMapper.readTree(body);
            return objectMapper.writeValueAsString(node);
        } catch (Exception ignored) {
            return body;
        }
    }

    private boolean shouldRetryTeapot(String method, String bodyType, String body) {
        boolean methodWithBody = "POST".equals(method) || "PUT".equals(method) || "PATCH".equals(method);
        boolean hasBody = body != null && !body.isBlank();
        boolean jsonBody = (bodyType != null && bodyType.equalsIgnoreCase("json")) || looksLikeJson(body);
        return methodWithBody && hasBody && jsonBody;
    }

    private ResponseEntity<String> executeTeapotSafeRetry(RestTemplate restTemplate,
                                                          String requestUrl,
                                                          String method,
                                                          String resolvedHeadersJson,
                                                          String normalizedBody) {
        HttpHeaders retryHeaders = buildHeaders(resolvedHeadersJson, "json", normalizedBody, method);
        retryHeaders.set(HttpHeaders.CONTENT_TYPE, "application/json");
        retryHeaders.set(HttpHeaders.ACCEPT, "application/json");
        if (!retryHeaders.containsKey(HttpHeaders.USER_AGENT)) {
            retryHeaders.set(HttpHeaders.USER_AGENT, "SQAI-Performance-Engine/1.0");
        }

        HttpEntity<String> requestEntity = new HttpEntity<>(normalizedBody, retryHeaders);
        return restTemplate.exchange(
            sanitizeUrlForRestTemplate(requestUrl),
            HttpMethod.valueOf(method),
            requestEntity,
            String.class
        );
    }

    private String toJsonSafe(Object value) {
        try {
            return objectMapper.writeValueAsString(value == null ? new LinkedHashMap<>() : value);
        } catch (Exception e) {
            return "{}";
        }
    }

    // --- Punto 2: Resolución de variables ---

    private Map<String, String> loadVariableMap(String scriptId, String organizationId) {
        List<PerformanceScriptVariable> variables = variableRepository
            .findByScriptIdAndOrganizationIdOrderByCreatedAtAsc(scriptId, organizationId);
        Map<String, String> map = new LinkedHashMap<>();
        for (PerformanceScriptVariable v : variables) {
            String normalizedKey = normalizeVariableKey(v.getKey());
            if (normalizedKey != null && !normalizedKey.isBlank() && v.getValue() != null && !v.getValue().isBlank()) {
                map.put(normalizedKey, v.getValue());
            }
        }
        return map;
    }

    private String resolveVariables(String template, Map<String, String> variables) {
        if (template == null || template.isBlank() || variables.isEmpty()) {
            return template;
        }
        String result = template;
        for (Map.Entry<String, String> entry : variables.entrySet()) {
            String key = normalizeVariableKey(entry.getKey());
            if (key == null || key.isBlank()) {
                continue;
            }
            result = result.replace("${" + key + "}", entry.getValue());
            result = result.replace("{{" + key + "}}", entry.getValue());
        }
        return result;
    }

    private void applyExtractors(List<PerformanceScriptExtractor> extractors,
                                 String responseBody,
                                 String responseHeaders,
                                 Integer statusCode,
                                 Map<String, String> variableValues) {
        if (extractors == null || extractors.isEmpty()) {
            return;
        }

        Map<String, String> parsedHeaders = parseHeaders(responseHeaders);
        for (PerformanceScriptExtractor extractor : extractors) {
            String variableName = normalizeVariableKey(firstNonBlank(extractor.getTargetVariableName(), extractor.getVariableName()));
            if (variableName == null || variableName.isBlank()) {
                continue;
            }

            String source = firstNonBlank(extractor.getSource(), extractor.getExtractorType());
            String expression = extractor.getExpression();
            String value = extractValue(source, expression, responseBody, parsedHeaders, statusCode);
            if (value != null && !value.isBlank()) {
                variableValues.put(variableName, value);
            }
        }
    }

    private String extractValue(String source,
                                String expression,
                                String responseBody,
                                Map<String, String> responseHeaders,
                                Integer statusCode) {
        if (source == null) {
            source = "BODY_JSONPATH";
        }

        String normalized = source.trim().toUpperCase(Locale.ROOT);
        return switch (normalized) {
            case "STATUS_CODE", "RESPONSE_CODE" -> statusCode != null ? String.valueOf(statusCode) : null;
            case "HEADER" -> responseHeaders.getOrDefault(Objects.toString(expression, "").trim().toLowerCase(Locale.ROOT), null);
            case "BODY_REGEX" -> extractByRegex(responseBody, expression);
            default -> extractByJsonPath(responseBody, expression);
        };
    }

    private String extractByRegex(String body, String expression) {
        if (body == null || body.isBlank() || expression == null || expression.isBlank()) {
            return null;
        }
        try {
            java.util.regex.Matcher matcher = Pattern.compile(expression).matcher(body);
            if (matcher.find()) {
                return matcher.groupCount() >= 1 ? matcher.group(1) : matcher.group(0);
            }
        } catch (Exception ex) {
            log.warn("[LOCAL-ENGINE] Regex extractor inválido '{}': {}", expression, ex.getMessage());
        }
        return null;
    }

    private String extractByJsonPath(String body, String expression) {
        if (body == null || body.isBlank()) {
            return null;
        }
        String effectivePath = (expression == null || expression.isBlank()) ? "$" : expression.trim();
        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode node = readJsonPath(root, effectivePath);
            if (node == null || node.isMissingNode() || node.isNull()) {
                return null;
            }
            if (node.isValueNode()) {
                return node.asText();
            }
            return objectMapper.writeValueAsString(node);
        } catch (Exception ex) {
            return null;
        }
    }

    private JsonNode readJsonPath(JsonNode root, String jsonPath) {
        if (root == null || jsonPath == null || jsonPath.isBlank()) {
            return null;
        }
        if ("$".equals(jsonPath)) {
            return root;
        }

        // Conversión básica JSONPath ($.a.b[0]) -> pointer (/a/b/0)
        String pointer = jsonPath.trim();
        if (pointer.startsWith("$")) {
            pointer = pointer.substring(1);
        }
        pointer = pointer.replaceAll("\\['([^']+)'\\]", "/$1");
        pointer = pointer.replaceAll("\\[\\\"([^\\\"]+)\\\"\\]", "/$1");
        pointer = pointer.replaceAll("\\[(\\d+)]", "/$1");
        pointer = pointer.replace('.', '/');
        if (!pointer.startsWith("/")) {
            pointer = "/" + pointer;
        }
        return root.at(pointer);
    }

    private Map<String, String> parseHeaders(String responseHeadersJson) {
        if (responseHeadersJson == null || responseHeadersJson.isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> raw = objectMapper.readValue(responseHeadersJson, new TypeReference<Map<String, Object>>() {});
            Map<String, String> normalized = new LinkedHashMap<>();
            raw.forEach((k, v) -> {
                if (k != null && v != null) {
                    normalized.put(k.trim().toLowerCase(Locale.ROOT), String.valueOf(v));
                }
            });
            return normalized;
        } catch (Exception ex) {
            return Map.of();
        }
    }

    private AssertionEvaluation evaluateAssertions(List<PerformanceScriptAssertion> assertions,
                                                   Integer statusCode,
                                                   long responseTime,
                                                   String responseBody) {
        if (assertions == null || assertions.isEmpty()) {
            return new AssertionEvaluation(true, null, "[]");
        }

        List<Map<String, Object>> results = new ArrayList<>();
        Map<String, Boolean> groupPassed = new LinkedHashMap<>();
        Map<String, Set<String>> groupExpectedValues = new LinkedHashMap<>();
        Map<String, String> groupActualValues = new LinkedHashMap<>();
        Map<String, String> groupLabels = new LinkedHashMap<>();
        List<String> failures = new ArrayList<>();

        for (PerformanceScriptAssertion assertion : assertions) {
            String type = canonicalAssertionType(assertion.getAssertionType());
            String operator = canonicalComparator(assertion.getComparator());
            String expected = firstNonBlank(assertion.getExpectedValue(), assertion.getExpression(), "");
            String actual = "RESPONSE_CODE".equals(type)
                ? (statusCode != null ? String.valueOf(statusCode) : "")
                : Objects.toString(responseBody, "");

            boolean passed = compare(actual, expected, operator, type);

            String groupKey = buildAssertionGroupKey(type, operator, assertion.getExpression());
            groupPassed.merge(groupKey, passed, (previous, current) -> previous || current);
            groupExpectedValues.computeIfAbsent(groupKey, key -> new LinkedHashSet<>()).add(expected);
            groupActualValues.put(groupKey, actual);
            groupLabels.putIfAbsent(groupKey, firstNonBlank(assertion.getName(), type));

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("name", assertion.getName());
            item.put("type", type);
            item.put("operator", operator);
            item.put("expected", expected);
            item.put("actual", actual);
            item.put("passed", passed);
            if ("TEXT_RESPONSE".equals(type)) {
                item.put("responseTimeMs", responseTime);
            }
            results.add(item);
        }

        boolean allGroupsPassed = groupPassed.values().stream().allMatch(Boolean::booleanValue);
        if (!allGroupsPassed) {
            for (Map.Entry<String, Boolean> entry : groupPassed.entrySet()) {
                if (Boolean.TRUE.equals(entry.getValue())) {
                    continue;
                }
                String key = entry.getKey();
                String label = groupLabels.getOrDefault(key, "assertion");
                String expectedOptions = String.join(" | ", groupExpectedValues.getOrDefault(key, Set.of()));
                String actualValue = groupActualValues.getOrDefault(key, "");
                failures.add(label + " [expected(any)=" + expectedOptions + ", actual=" + actualValue + "]");
            }
        }

        String serialized = toJsonSafe(results);
        String failureMessage = allGroupsPassed ? null : "Aserciones fallidas: " + String.join("; ", failures);
        return new AssertionEvaluation(allGroupsPassed, failureMessage, serialized);
    }

    private String buildAssertionGroupKey(String type, String operator, String expression) {
        String normalizedType = Objects.toString(type, "TEXT_RESPONSE").trim().toUpperCase(Locale.ROOT);
        String normalizedOperator = Objects.toString(operator, "equals").trim().toLowerCase(Locale.ROOT);
        String normalizedExpression = Objects.toString(expression, "").trim();
        if (normalizedExpression.isBlank()) {
            normalizedExpression = "RESPONSE_CODE".equals(normalizedType) ? "response.status" : "response.body";
        }
        return normalizedType + "::" + normalizedOperator + "::" + normalizedExpression.toLowerCase(Locale.ROOT);
    }

    private boolean compare(String actual, String expected, String operator, String type) {
        String safeActual = actual == null ? "" : actual;
        String safeExpected = expected == null ? "" : expected;

        return switch (operator) {
            case "contains", "substring" -> safeActual.contains(safeExpected);
            case "matches" -> {
                try {
                    yield Pattern.compile(safeExpected).matcher(safeActual).find();
                } catch (Exception ex) {
                    yield false;
                }
            }
            case "not" -> "RESPONSE_CODE".equals(type)
                ? !safeActual.equals(safeExpected)
                : !safeActual.contains(safeExpected);
            case "or" -> {
                String[] options = safeExpected.split("\\|");
                boolean ok = false;
                for (String option : options) {
                    String trimmed = option.trim();
                    if (trimmed.isEmpty()) {
                        continue;
                    }
                    if ("RESPONSE_CODE".equals(type)) {
                        if (safeActual.equals(trimmed)) {
                            ok = true;
                            break;
                        }
                    } else if (safeActual.contains(trimmed)) {
                        ok = true;
                        break;
                    }
                }
                yield ok;
            }
            default -> safeActual.equals(safeExpected);
        };
    }

    private String canonicalAssertionType(String rawType) {
        if (rawType == null || rawType.isBlank()) {
            return "TEXT_RESPONSE";
        }
        String normalized = rawType.trim().toUpperCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "RESPONSE_CODE", "STATUS_CODE", "HTTP_STATUS", "CODE" -> "RESPONSE_CODE";
            default -> "TEXT_RESPONSE";
        };
    }

    private String canonicalComparator(String rawComparator) {
        if (rawComparator == null || rawComparator.isBlank()) {
            return "equals";
        }
        String normalized = rawComparator.trim().toLowerCase(Locale.ROOT).replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "=", "==", "eq", "equals", "equal" -> "equals";
            case "contains", "contain" -> "contains";
            case "matches", "match", "regex", "regexp", "~" -> "matches";
            case "substring", "substr" -> "substring";
            case "!=", "<>", "not", "not_equals", "notequals" -> "not";
            case "or", "any" -> "or";
            default -> "equals";
        };
    }

    private String normalizeVariableKey(String key) {
        if (key == null || key.isBlank()) {
            return key;
        }
        String normalized = key.trim();
        normalized = normalized.replaceAll("^\\$\\{([^}]+)}$", "$1");
        normalized = normalized.replaceAll("^\\{\\{([^}]+)}}$", "$1");
        return normalized.trim();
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

    private String appendMessage(String current, String addition) {
        if (addition == null || addition.isBlank()) {
            return current;
        }
        if (current == null || current.isBlank()) {
            return addition;
        }
        return current + " | " + addition;
    }

    private record AssertionEvaluation(boolean passed, String failureMessage, String resultsJson) {}

    // --- Punto 3: Extracción de token auth del response ---

    private static final List<String> TOKEN_FIELD_CANDIDATES = List.of(
        "token", "access_token", "accessToken", "id_token", "idToken",
        "bearer", "jwt", "auth_token", "authToken", "sessionToken", "session_token"
    );

    private void extractAndStoreToken(String responseBody, Map<String, String> variableValues) {
        if (responseBody == null || responseBody.isBlank()) {
            return;
        }
        try {
            JsonNode root = objectMapper.readTree(responseBody);
            for (String candidate : TOKEN_FIELD_CANDIDATES) {
                if (root.has(candidate) && root.get(candidate).isTextual()) {
                    String tokenValue = root.get(candidate).asText();
                    if (!tokenValue.isBlank()) {
                        // Almacenar como variable de sesión para pasos posteriores
                        variableValues.put(candidate, tokenValue);
                        variableValues.put("token", tokenValue);
                        variableValues.put("access_token", tokenValue);
                        log.info("[LOCAL-ENGINE] Token extraído del campo '{}' y disponible como variable para el siguiente paso", candidate);
                        return;
                    }
                }
            }
            // Buscar un nivel más profundo (ej: { "data": { "token": "..." } })
            root.fields().forEachRemaining(entry -> {
                JsonNode child = entry.getValue();
                if (child.isObject()) {
                    for (String candidate : TOKEN_FIELD_CANDIDATES) {
                        if (child.has(candidate) && child.get(candidate).isTextual()) {
                            String tokenValue = child.get(candidate).asText();
                            if (!tokenValue.isBlank()) {
                                variableValues.put(candidate, tokenValue);
                                variableValues.put("token", tokenValue);
                                variableValues.put("access_token", tokenValue);
                                log.info("[LOCAL-ENGINE] Token extraído de '{}.{}' para el siguiente paso", entry.getKey(), candidate);
                            }
                        }
                    }
                }
            });
        } catch (Exception e) {
            // El body no es JSON; no extraer token
        }
    }
}
