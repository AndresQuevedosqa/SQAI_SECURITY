package com.performance.scriptsPerformance.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.performance.scriptsPerformance.dto.CreateAssertionDto;
import com.performance.scriptsPerformance.dto.CreateExtractorDto;
import com.performance.scriptsPerformance.dto.CreateScriptDto;
import com.performance.scriptsPerformance.dto.CreateScriptVariableDto;
import com.performance.scriptsPerformance.dto.CreateStepDto;
import com.performance.scriptsPerformance.dto.ImportResultDto;
import com.performance.scriptsPerformance.dto.ImportedAssertionDto;
import com.performance.scriptsPerformance.dto.ImportedExtractorDto;
import com.performance.scriptsPerformance.dto.ImportedStepDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptDto;
import com.performance.scriptsPerformance.dto.ScriptVariableDto;
import com.performance.scriptsPerformance.exception.ImportFormatException;
import com.performance.scriptsPerformance.validator.PerformanceScriptValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Servicio que parsea colecciones externas (Postman, Swagger/OpenAPI, cURL)
 * y las convierte en steps de PerformanceScript.
 *
 * Soporta importación de métodos HTTP estándar incluyendo DELETE y
 * valida que las URLs de producciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n sean advertidas.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PerformanceImportService {

    private final ObjectMapper objectMapper;
    private final PerformanceScriptValidator scriptValidator;
    private final PerformanceScriptCaseService caseService;
    private final PerformanceScriptVariableService scriptVariableService;
    private final PerformanceScriptService scriptService;

    private static final List<String> BLOCKED_METHODS = List.of();
    private static final List<String> ALLOWED_HTTP_METHODS = List.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS");
    private static final Pattern VARIABLE_PATTERN = Pattern.compile("\\$\\{([^}]+)}|\\{\\{([^}]+)}}");
    private static final Pattern POSTMAN_STATUS_HAVE_PATTERN = Pattern.compile("(?i)pm\\.response\\.to\\.have\\.status\\((\\d{3})\\)");
    private static final Pattern POSTMAN_STATUS_EXPECT_PATTERN = Pattern.compile("(?i)pm\\.expect\\(\\s*pm\\.response\\.code\\s*\\)\\.to\\.(?:eql|equal)\\((\\d{3})\\)");
    private static final Pattern POSTMAN_JSON_BODY_PATTERN = Pattern.compile("(?i)pm\\.response\\.to\\.have\\.jsonBody\\(\\s*(?:[\"']([^\"']+)[\"'])?\\s*\\)");
    private static final Pattern POSTMAN_RESPONSE_ALIAS_PATTERN = Pattern.compile("(?i)(?:var|let|const)\\s+([a-zA-Z_][a-zA-Z0-9_]*)\\s*=\\s*pm\\.response\\.json\\(\\s*\\)\\s*;");
    private static final Pattern POSTMAN_SET_VARIABLE_PATTERN = Pattern.compile("(?i)pm\\.(?:globals|environment|collectionvariables|variables)\\.set\\(\\s*[\"']([^\"']+)[\"']\\s*,\\s*([^\\r\\n;]+)");

    // PatrÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n para detectar URLs de producciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n (heurÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â­stico bÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¡sico)
    private static final Pattern PRODUCTION_URL_PATTERN = Pattern.compile(
            "(?i)(https?://)((?!localhost|127\\.0\\.0\\.1|staging|dev|test|qa|uat|sandbox)[a-z0-9\\-\\.]+)(\\.co|m\\.ar|m\\.mx|\\.io|\\.net|\\.org)"
    );

    /**
     * Importa requests desde una colecciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n Postman Collection v2.1.
     *
     * @param postmanJson JSON de la colecciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n Postman v2.1
     * @return ImportResultDto con steps generados y advertencias
     */
    public ImportResultDto importFromPostman(String postmanJson) {
        try {
            JsonNode root = objectMapper.readTree(postmanJson);

            // Validar que tiene la estructura de Postman v2.1
            if (!root.has("info") || !root.has("item")) {
                throw new ImportFormatException("POSTMAN", "El JSON no tiene estructura vÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¡lida de Postman Collection v2.1 (requiere 'info' e 'item')");
            }

            JsonNode infoNode = root.get("info");
            String schema = infoNode.has("schema") ? infoNode.get("schema").asText("") : "";
            if (!schema.contains("v2.1") && !schema.contains("v2")) {
                log.warn("Schema Postman no confirmado como v2.1: {}", schema);
            }

            List<ImportedStepDto> importedSteps = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            List<String> omitted = new ArrayList<>();
            AtomicInteger counter = new AtomicInteger(1);

            // Procesar recursivamente items (pueden tener carpetas anidadas)
            processPostmanItems(root.get("item"), importedSteps, warnings, omitted, counter, "");

            return buildResult(importedSteps, warnings, omitted,
                    importedSteps.size() + omitted.size());

        } catch (ImportFormatException e) {
            throw e;
        } catch (Exception e) {
            throw new ImportFormatException("POSTMAN", "JSON invÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¡lido o malformado: " + e.getMessage(), e);
        }
    }

    /**
     * Importa endpoints desde una especificaciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n Swagger/OpenAPI 2.x/3.x en JSON o YAML.
     *
     * @param swaggerContent contenido de la especificaciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n en JSON o YAML
     * @return ImportResultDto con steps generados y advertencias
     */
    public ImportResultDto importFromSwagger(String swaggerContent) {
        try {
            JsonNode root = parseJsonOrYaml(swaggerContent);

            // Detectar versiÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n: OpenAPI 3.x vs Swagger 2.x
            boolean isOpenApi3 = root.has("openapi");
            boolean isSwagger2 = root.has("swagger");

            if (!isOpenApi3 && !isSwagger2) {
                throw new ImportFormatException("SWAGGER", "No se reconoce como Swagger 2.x ni OpenAPI 3.x");
            }

            String baseUrl = extractSwaggerBaseUrl(root, isOpenApi3);
            JsonNode pathsNode = root.get("paths");

            if (pathsNode == null) {
                throw new ImportFormatException("SWAGGER", "El documento no contiene secciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n 'paths'");
            }

            List<ImportedStepDto> importedSteps = new ArrayList<>();
            List<String> warnings = new ArrayList<>();
            List<String> omitted = new ArrayList<>();
            int totalFound = 0;
            int stepOrder = 1;

            Iterator<Map.Entry<String, JsonNode>> pathsIterator = pathsNode.fields();
            while (pathsIterator.hasNext()) {
                Map.Entry<String, JsonNode> pathEntry = pathsIterator.next();
                String path = pathEntry.getKey();
                JsonNode methodsNode = pathEntry.getValue();

                Iterator<Map.Entry<String, JsonNode>> methodsIterator = methodsNode.fields();
                while (methodsIterator.hasNext()) {
                    Map.Entry<String, JsonNode> methodEntry = methodsIterator.next();
                    String method = methodEntry.getKey().toUpperCase();
                    JsonNode operationNode = methodEntry.getValue();

                    totalFound++;

                    // Ignorar "parameters", "summary" y otros campos no-HTTP
                    if (!ALLOWED_HTTP_METHODS.contains(method) && !BLOCKED_METHODS.contains(method)) {
                        continue;
                    }

                    String stepName = operationNode.has("summary")
                            ? operationNode.get("summary").asText()
                            : method + " " + path;

                    String fullPath = baseUrl != null ? baseUrl + path : path;

                    // Advertencia si URL parece producciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n
                    if (PRODUCTION_URL_PATTERN.matcher(fullPath).find()) {
                        warnings.add("Posible URL de producciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n detectada: " + fullPath);
                    }

                    importedSteps.add(ImportedStepDto.builder()
                            .name(stepName)
                            .method(method)
                            .path(normalizePath(fullPath))
                            .headersJson("{}")
                            .queryParamsJson("{}")
                            .stepOrder(stepOrder++)
                            .build());
                }
            }

            return buildResult(importedSteps, warnings, omitted, totalFound);

        } catch (ImportFormatException e) {
            throw e;
        } catch (Exception e) {
            throw new ImportFormatException("SWAGGER", "Contenido invÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¡lido o malformado: " + e.getMessage(), e);
        }
    }

    /**
     * Importa un request a partir de un comando cURL.
     * Extrae mÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â©todo, URL, headers y body.
     *
     * @param curlCommand lÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â­nea de comando cURL completa
     * @return ImportResultDto con un ÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Âºnico step generado
     */
    public ImportResultDto importFromCurl(String curlCommand) {
        if (curlCommand == null || curlCommand.isBlank()) {
            throw new ImportFormatException("CURL", "El comando cURL no puede estar vacÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â­o");
        }

        String normalizedCurl = curlCommand.trim().replaceAll("\\\\\\s*\n", " ").replaceAll("\\s+", " ");

        // Extraer mÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â©todo (-X METHOD o --request METHOD)
        String method = "GET"; // default cuando no se especifica
        Pattern methodPattern = Pattern.compile("(?i)(?:-X|--request)\\s+([A-Z]+)");
        Matcher methodMatcher = methodPattern.matcher(normalizedCurl);
        if (methodMatcher.find()) {
            method = methodMatcher.group(1).toUpperCase();
        } else if (normalizedCurl.contains("-d ") || normalizedCurl.contains("--data")) {
            method = "POST"; // si tiene datos pero no mÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â©todo explÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â­cito, asumir POST
        }

        // Extraer URL
        String url = extractCurlUrl(normalizedCurl);
        if (url == null || url.isBlank()) {
            throw new ImportFormatException("CURL", "No se pudo extraer la URL del comando cURL");
        }

        // Extraer headers (-H "Key: Value")
        Map<String, String> headers = new HashMap<>();
        Pattern headerPattern = Pattern.compile("(?i)(?:-H|--header)\\s+['\"]([^'\"]+)['\"]");
        Matcher headerMatcher = headerPattern.matcher(normalizedCurl);
        while (headerMatcher.find()) {
            String headerLine = headerMatcher.group(1);
            int colonIdx = headerLine.indexOf(':');
            if (colonIdx > 0) {
                String headerName = headerLine.substring(0, colonIdx).trim();
                String headerValue = headerLine.substring(colonIdx + 1).trim();
                headers.put(headerName, headerValue);
            }
        }

        // Extraer body (-d o --data)
        String body = null;
        Pattern bodyPattern = Pattern.compile("(?i)(?:-d|--data(?:-raw|-binary)?)\\s+['\"]([^'\"]*)['\"]");
        Matcher bodyMatcher = bodyPattern.matcher(normalizedCurl);
        if (bodyMatcher.find()) {
            body = bodyMatcher.group(1);
        }

        // Detectar content-type del body
        String bodyType = "raw";
        if (headers.containsKey("Content-Type")) {
            String contentType = headers.get("Content-Type").toLowerCase();
            if (contentType.contains("application/json")) {
                bodyType = "json";
            } else if (contentType.contains("application/x-www-form-urlencoded")) {
                bodyType = "form";
            } else if (contentType.contains("multipart/form-data")) {
                bodyType = "multipart";
            }
        }

        // Normalizar ruta: extraer solo el path si tiene URL completa
        String path = normalizePath(url);

        // Advertencias
        List<String> warnings = new ArrayList<>();
        if (PRODUCTION_URL_PATTERN.matcher(url).find()) {
            warnings.add("Posible URL de producciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n detectada: " + url);
        }

        // Serializar headers a JSON
        String headersJson = serializeMapToJson(headers);

        ImportedStepDto step = ImportedStepDto.builder()
                .name(method + " " + path)
                .method(method)
                .path(path)
                .headersJson(headersJson)
                .queryParamsJson("{}")
                .body(body)
                .bodyType(body != null ? bodyType : null)
                .stepOrder(1)
                .build();

        return buildResult(List.of(step), warnings, List.of(), 1);
    }

    /**
     * Router que detecta el formato y delega al mÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â©todo correspondiente.
     *
     * @param content contenido del archivo
     * @param format  formato: "POSTMAN", "SWAGGER", "CURL"
     * @return ImportResultDto con los steps generados
     */
    public ImportResultDto importStepsFromFile(String content, String format) {
        if (format == null || format.isBlank()) {
            throw new ImportFormatException("UNKNOWN", "El formato no puede ser nulo o vacÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â­o");
        }

        return switch (format.toUpperCase()) {
            case "POSTMAN" -> importFromPostman(content);
            case "SWAGGER", "OPENAPI" -> importFromSwagger(content);
            case "CURL" -> importFromCurl(content);
            default -> throw new ImportFormatException(format, "Formato no soportado. Valores vÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¡lidos: POSTMAN, SWAGGER, OPENAPI, CURL");
        };
    }

    /**
     * Importa requests desde un archivo real subido por multipart/form-data.
     */
    public ImportResultDto importStepsFromUploadedFile(MultipartFile file, String format) {
        if (file == null || file.isEmpty()) {
            throw new ImportFormatException("UNKNOWN", "El archivo a importar no puede estar vacÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â­o");
        }

        try {
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            String resolvedFormat = resolveImportFormat(format, file.getOriginalFilename(), content);
            return importStepsFromFile(content, resolvedFormat);
        } catch (IOException e) {
            throw new ImportFormatException("UNKNOWN", "No se pudo leer el archivo enviado", e);
        }
    }

    /**
     * Importa una colecciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n/archivo y persiste directamente steps y variables en un script padre existente.
     */
    public PerformanceScriptDto importAndAttachToScript(String scriptId,
                                                        String content,
                                                        String format,
                                                        String organizationId,
                                                        String currentUserId) {
        if (scriptId == null || scriptId.isBlank()) {
            return importToNewScript(content, format, organizationId, currentUserId);
        }

        ImportResultDto importResult = importStepsFromFile(content, format);

        Map<String, PerformanceStepImportContext> stepContexts = new LinkedHashMap<>();
        for (ImportedStepDto importedStep : importResult.getImportedSteps()) {
            CreateStepDto createStepDto = CreateStepDto.builder()
                    .stepOrder(importedStep.getStepOrder())
                    .name(importedStep.getName())
                    .method(importedStep.getMethod())
                    .path(importedStep.getPath())
                    .headersJson(importedStep.getHeadersJson())
                    .queryParamsJson(importedStep.getQueryParamsJson())
                    .bodyType(importedStep.getBodyType())
                    .body(importedStep.getBody())
                    .enabled(Boolean.TRUE)
                    .build();

            String persistedStepId = caseService.addStep(scriptId, createStepDto, organizationId, currentUserId).getId();
            stepContexts.put(persistedStepId, new PerformanceStepImportContext(persistedStepId, importedStep));
        }

        persistDetectedVariables(scriptId, content, format, organizationId, currentUserId, stepContexts);
        persistImportedAssertions(scriptId, organizationId, currentUserId, stepContexts);
        persistImportedExtractors(scriptId, organizationId, currentUserId, stepContexts);

        return scriptService.getScriptDetail(scriptId, organizationId);
    }

    public PerformanceScriptDto importAndAttachToScriptFromUploadedFile(String scriptId,
                                                                        MultipartFile file,
                                                                        String format,
                                                                        String organizationId,
                                                                        String currentUserId) {
        if (file == null || file.isEmpty()) {
            throw new ImportFormatException("UNKNOWN", "El archivo a importar no puede estar vacÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â­o");
        }

        if (scriptId == null || scriptId.isBlank()) {
            return importToNewScriptFromUploadedFile(file, format, organizationId, currentUserId);
        }

        try {
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            String resolvedFormat = resolveImportFormat(format, file.getOriginalFilename(), content);
            return importAndAttachToScript(scriptId, content, resolvedFormat, organizationId, currentUserId);
        } catch (IOException e) {
            throw new ImportFormatException("UNKNOWN", "No se pudo leer el archivo enviado", e);
        }
    }

    /**
     * Importa una colección/contenido y crea un nuevo script con los steps importados.
     * Se usa cuando NO se proporciona scriptId (crear vs adjuntar).
     */
    public PerformanceScriptDto importToNewScript(String content,
                                                  String format,
                                                  String organizationId,
                                                  String currentUserId) {
        ImportResultDto importResult = importStepsFromFile(content, format);

        // Crear nuevo script con nombre por defecto
        CreateScriptDto newScriptRequest = CreateScriptDto.builder()
                .name("Imported Script - " + System.currentTimeMillis())
                .description("Script creado automáticamente al importar colección")
                .scriptType("HTTP")
                .testMode(true)
                .build();

        PerformanceScriptDto newScript = scriptService.createScript(newScriptRequest, organizationId, currentUserId);
        String newScriptId = newScript.getId();

        // Adjuntar los steps importados al nuevo script
        Map<String, PerformanceStepImportContext> stepContexts = new LinkedHashMap<>();
        for (ImportedStepDto importedStep : importResult.getImportedSteps()) {
            CreateStepDto createStepDto = CreateStepDto.builder()
                    .stepOrder(importedStep.getStepOrder())
                    .name(importedStep.getName())
                    .method(importedStep.getMethod())
                    .path(importedStep.getPath())
                    .headersJson(importedStep.getHeadersJson())
                    .queryParamsJson(importedStep.getQueryParamsJson())
                    .bodyType(importedStep.getBodyType())
                    .body(importedStep.getBody())
                    .enabled(Boolean.TRUE)
                    .build();

            String persistedStepId = caseService.addStep(newScriptId, createStepDto, organizationId, currentUserId).getId();
            stepContexts.put(persistedStepId, new PerformanceStepImportContext(persistedStepId, importedStep));
        }

        persistDetectedVariables(newScriptId, content, format, organizationId, currentUserId, stepContexts);
        persistImportedAssertions(newScriptId, organizationId, currentUserId, stepContexts);
        persistImportedExtractors(newScriptId, organizationId, currentUserId, stepContexts);

        return scriptService.getScriptDetail(newScriptId, organizationId);
    }

    /**
     * Importa una colección desde archivo y crea un nuevo script con los steps importados.
     * Se usa cuando NO se proporciona scriptId (crear vs adjuntar).
     */
    public PerformanceScriptDto importToNewScriptFromUploadedFile(MultipartFile file,
                                                                  String format,
                                                                  String organizationId,
                                                                  String currentUserId) {
        if (file == null || file.isEmpty()) {
            throw new ImportFormatException("UNKNOWN", "El archivo a importar no puede estar vacío");
        }

        try {
            String content = new String(file.getBytes(), StandardCharsets.UTF_8);
            String resolvedFormat = resolveImportFormat(format, file.getOriginalFilename(), content);
            return importToNewScript(content, resolvedFormat, organizationId, currentUserId);
        } catch (IOException e) {
            throw new ImportFormatException("UNKNOWN", "No se pudo leer el archivo enviado", e);
        }
    }

    // ---- Helpers privados ----

    private void persistDetectedVariables(String scriptId,
                                          String content,
                                          String format,
                                          String organizationId,
                                          String currentUserId,
                                          Map<String, PerformanceStepImportContext> stepContexts) {
        Map<String, String> postmanDefaults = extractPostmanVariableDefaults(content, format);
        Map<String, Set<String>> variableToSteps = new LinkedHashMap<>();

        for (PerformanceStepImportContext context : stepContexts.values()) {
            Set<String> names = detectVariablesForStep(context.importedStep());
            for (String variableName : names) {
                variableToSteps.computeIfAbsent(variableName, ignored -> new LinkedHashSet<>()).add(context.stepId());
            }
        }

        Set<String> existingKeys = scriptVariableService.listVariables(scriptId, organizationId)
                .stream()
                .map(variable -> buildVariableUniquenessKey(variable.getKey(), variable.getStepId()))
                .collect(java.util.stream.Collectors.toSet());

        for (Map.Entry<String, Set<String>> entry : variableToSteps.entrySet()) {
            String variableName = entry.getKey();
            Set<String> targetSteps = entry.getValue();

            String scopedStepId = postmanDefaults.containsKey(variableName) || targetSteps.size() > 1
                    ? null
                    : targetSteps.iterator().next();

            String uniquenessKey = buildVariableUniquenessKey(variableName, scopedStepId);
            if (existingKeys.contains(uniquenessKey)) {
                continue;
            }

            scriptVariableService.createVariable(
                    scriptId,
                    CreateScriptVariableDto.builder()
                            .stepId(scopedStepId)
                            .key(variableName)
                            .value(postmanDefaults.getOrDefault(variableName, ""))
                            .scope("imported")
                            .build(),
                    organizationId,
                    currentUserId
            );
            existingKeys.add(uniquenessKey);
        }
    }

    private Set<String> detectVariablesForStep(ImportedStepDto step) {
        Set<String> variableNames = new LinkedHashSet<>();
        collectVariables(variableNames, step.getPath());
        collectVariables(variableNames, step.getHeadersJson());
        collectVariables(variableNames, step.getQueryParamsJson());
        collectVariables(variableNames, step.getBody());
        return variableNames;
    }

    private void collectVariables(Set<String> sink, String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            return;
        }

        Matcher matcher = VARIABLE_PATTERN.matcher(rawValue);
        while (matcher.find()) {
            String variableName = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
            if (variableName != null && !variableName.isBlank()) {
                sink.add(variableName.trim());
            }
        }
    }

    private Map<String, String> extractPostmanVariableDefaults(String content, String format) {
        if (format == null || !"POSTMAN".equalsIgnoreCase(format)) {
            return Map.of();
        }

        try {
            JsonNode root = objectMapper.readTree(content);
            JsonNode variablesNode = root.get("variable");
            if (variablesNode == null || !variablesNode.isArray()) {
                return Map.of();
            }

            Map<String, String> defaults = new LinkedHashMap<>();
            for (JsonNode variableNode : variablesNode) {
                String key = variableNode.has("key") ? variableNode.get("key").asText("") : "";
                if (key.isBlank()) {
                    continue;
                }
                String value = variableNode.has("value") ? variableNode.get("value").asText("") : "";
                defaults.put(key, value);
            }
            return defaults;
        } catch (Exception ex) {
            log.warn("No se pudieron extraer variables por defecto de Postman: {}", ex.getMessage());
            return Map.of();
        }
    }

    private String resolveImportFormat(String requestedFormat, String originalFilename, String content) {
        if (requestedFormat != null && !requestedFormat.isBlank()) {
            return requestedFormat.trim();
        }

        String normalizedFilename = originalFilename == null ? "" : originalFilename.trim().toLowerCase();
        if (normalizedFilename.endsWith(".postman_collection.json") || normalizedFilename.contains("postman")) {
            return "POSTMAN";
        }
        if (normalizedFilename.endsWith(".yaml") || normalizedFilename.endsWith(".yml")
                || normalizedFilename.contains("swagger") || normalizedFilename.contains("openapi")) {
            return "SWAGGER";
        }

        String trimmedContent = content == null ? "" : content.trim();
        if (trimmedContent.regionMatches(true, 0, "curl ", 0, 5)) {
            return "CURL";
        }

        try {
            JsonNode root = parseJsonOrYaml(content);
            if (root.has("info") && root.has("item")) {
                return "POSTMAN";
            }
            if (root.has("openapi") || root.has("swagger") || root.has("paths")) {
                return "SWAGGER";
            }
        } catch (ImportFormatException ignored) {
            // Se informa error mÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¡s claro abajo si no se pudo inferir.
        }

        throw new ImportFormatException("UNKNOWN", "No se pudo inferir el formato del archivo. EnvÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â­e el parÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â¡metro 'format'.");
    }

    private String buildVariableUniquenessKey(String key, String stepId) {
        return key + "::" + Objects.toString(stepId, "GLOBAL");
    }

    private record PerformanceStepImportContext(String stepId, ImportedStepDto importedStep) {
    }

    /**
     * Procesa items de Postman recursivamente (soporta carpetas/items anidados).
     */
    private void processPostmanItems(JsonNode items,
                                     List<ImportedStepDto> importedSteps,
                                     List<String> warnings,
                                     List<String> omitted,
                                     AtomicInteger stepOrder,
                                     String folderPrefix) {
        if (items == null || !items.isArray()) {
            return;
        }

        for (JsonNode item : items) {
            // Si tiene sub-items, es una carpeta - recursiÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n
            if (item.has("item")) {
                String folderName = item.has("name") ? item.get("name").asText("") : "";
                String prefix = folderPrefix.isBlank() ? folderName : folderPrefix + "/" + folderName;
                processPostmanItems(item.get("item"), importedSteps, warnings, omitted, stepOrder, prefix);
                continue;
            }

            // Es un request individual
            if (!item.has("request")) {
                continue;
            }

            JsonNode requestNode = item.get("request");
            String name = item.has("name") ? item.get("name").asText("Request") : "Request";
            if (!folderPrefix.isBlank()) {
                name = folderPrefix + "/" + name;
            }

            // Extraer mÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â©todo
            String method = "GET";
            if (requestNode.has("method")) {
                method = requestNode.get("method").asText("GET").toUpperCase();
            }

            // Extraer URL
            String path = "";
            if (requestNode.has("url")) {
                JsonNode urlNode = requestNode.get("url");
                if (urlNode.isTextual()) {
                    path = normalizePath(urlNode.asText());
                } else if (urlNode.has("raw")) {
                    path = normalizePath(urlNode.get("raw").asText());
                }
            }

            if (PRODUCTION_URL_PATTERN.matcher(path).find()) {
                warnings.add("Posible URL de producciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n en '" + name + "': " + path);
            }

            // Extraer headers
            Map<String, String> headers = new HashMap<>();
            if (requestNode.has("header") && requestNode.get("header").isArray()) {
                for (JsonNode h : requestNode.get("header")) {
                    if (h.has("key") && h.has("value") && !h.has("disabled")) {
                        headers.put(h.get("key").asText(), h.get("value").asText());
                    }
                }
            }

            // Extraer body
            String body = null;
            String bodyType = null;
            if (requestNode.has("body")) {
                JsonNode bodyNode = requestNode.get("body");
                String mode = bodyNode.has("mode") ? bodyNode.get("mode").asText() : null;
                if ("raw".equals(mode) && bodyNode.has("raw")) {
                    body = bodyNode.get("raw").asText();
                    bodyType = "raw";
                    // Detectar JSON por el options.language
                    if (bodyNode.has("options")) {
                        JsonNode opts = bodyNode.get("options");
                        if (opts.has("raw") && opts.get("raw").has("language")) {
                            if ("json".equalsIgnoreCase(opts.get("raw").get("language").asText())) {
                                bodyType = "json";
                            }
                        }
                    }
                } else if ("urlencoded".equals(mode)) {
                    bodyType = "form";
                } else if ("formdata".equals(mode)) {
                    bodyType = "multipart";
                }
            }

            // Extraer query params
            String queryParamsJson = "{}";
            if (requestNode.has("url")) {
                JsonNode urlNode = requestNode.get("url");
                if (urlNode.has("query") && urlNode.get("query").isArray()) {
                    Map<String, String> params = new HashMap<>();
                    for (JsonNode q : urlNode.get("query")) {
                        if (q.has("key") && !q.has("disabled")) {
                            params.put(q.get("key").asText(), q.has("value") ? q.get("value").asText("") : "");
                        }
                    }
                    queryParamsJson = serializeMapToJson(params);
                }
            }

                List<ImportedAssertionDto> assertions = extractPostmanAssertions(item, requestNode);
                List<ImportedExtractorDto> extractors = extractPostmanExtractors(item, requestNode);

            importedSteps.add(ImportedStepDto.builder()
                    .name(name)
                    .method(method)
                    .path(path)
                    .headersJson(serializeMapToJson(headers))
                    .queryParamsJson(queryParamsJson)
                    .body(body)
                    .bodyType(bodyType)
                    .stepOrder(stepOrder.getAndIncrement())
                    .assertions(assertions)
                    .extractors(extractors)
                    .build());
        }
    }

    private void persistImportedAssertions(String scriptId,
                                          String organizationId,
                                          String currentUserId,
                                          Map<String, PerformanceStepImportContext> stepContexts) {
        Set<String> existingKeys = caseService.listAssertions(scriptId, organizationId, currentUserId)
                .stream()
                .map(a -> a.getSourceStepId() + "::" + a.getAssertionType() + "::" + a.getExpression() + "::" + Objects.toString(a.getExpectedValue(), ""))
                .collect(java.util.stream.Collectors.toSet());

        for (PerformanceStepImportContext context : stepContexts.values()) {
            List<ImportedAssertionDto> assertions = context.importedStep().getAssertions();
            if (assertions == null || assertions.isEmpty()) {
                continue;
            }

            for (ImportedAssertionDto importedAssertion : assertions) {
                String key = context.stepId() + "::" + importedAssertion.getAssertionType() + "::" + importedAssertion.getExpression() + "::" + Objects.toString(importedAssertion.getExpectedValue(), "");
                if (existingKeys.contains(key)) {
                    continue;
                }

                caseService.addAssertion(
                        scriptId,
                        CreateAssertionDto.builder()
                                .name(importedAssertion.getName())
                                .description("Imported from Postman tests")
                                .assertionType(importedAssertion.getAssertionType())
                                .sourceStepId(context.stepId())
                                .expression(importedAssertion.getExpression())
                                .expectedValue(importedAssertion.getExpectedValue())
                                .build(),
                        organizationId,
                        currentUserId
                );
                existingKeys.add(key);
            }
        }
    }

    private List<ImportedAssertionDto> extractPostmanAssertions(JsonNode itemNode, JsonNode requestNode) {
        List<ImportedAssertionDto> assertions = new ArrayList<>();
        Set<String> uniqueness = new HashSet<>();
        collectAssertionsFromEvents(itemNode != null ? itemNode.get("event") : null, assertions, uniqueness);
        collectAssertionsFromEvents(requestNode != null ? requestNode.get("event") : null, assertions, uniqueness);
        return assertions;
    }

    private void persistImportedExtractors(String scriptId,
                                          String organizationId,
                                          String currentUserId,
                                          Map<String, PerformanceStepImportContext> stepContexts) {
        Set<String> existingKeys = caseService.listExtractors(scriptId, organizationId, currentUserId)
                .stream()
                .map(e -> e.getSourceStepId() + "::" + e.getExtractorType() + "::" + Objects.toString(e.getExpression(), "") + "::" + e.getTargetVariableName())
                .collect(java.util.stream.Collectors.toSet());

        for (PerformanceStepImportContext context : stepContexts.values()) {
            List<ImportedExtractorDto> extractors = context.importedStep().getExtractors();
            if (extractors == null || extractors.isEmpty()) {
                continue;
            }

            for (ImportedExtractorDto importedExtractor : extractors) {
                String normalizedTargetVariableName = importedExtractor.getTargetVariableName() != null
                        ? importedExtractor.getTargetVariableName().trim()
                        : null;
                if (normalizedTargetVariableName == null || normalizedTargetVariableName.isBlank()) {
                    log.warn("Extractor importado omitido por targetVariableName vacio. stepId={}, extractorType={}, expression={}",
                            context.stepId(), importedExtractor.getExtractorType(), importedExtractor.getExpression());
                    continue;
                }

                String key = context.stepId() + "::" + importedExtractor.getExtractorType() + "::" + Objects.toString(importedExtractor.getExpression(), "") + "::" + normalizedTargetVariableName;
                if (existingKeys.contains(key)) {
                    continue;
                }

                caseService.addExtractor(
                        scriptId,
                        CreateExtractorDto.builder()
                                .name(importedExtractor.getName())
                                .description("Imported from Postman tests")
                                .extractorType(importedExtractor.getExtractorType())
                                .sourceStepId(context.stepId())
                                .expression(importedExtractor.getExpression())
                                .targetVariableName(normalizedTargetVariableName)
                                .build(),
                        organizationId,
                        currentUserId
                );
                existingKeys.add(key);
            }
        }
    }

    private List<ImportedExtractorDto> extractPostmanExtractors(JsonNode itemNode, JsonNode requestNode) {
        List<ImportedExtractorDto> extractors = new ArrayList<>();
        Set<String> uniqueness = new HashSet<>();
        collectExtractorsFromEvents(itemNode != null ? itemNode.get("event") : null, extractors, uniqueness);
        collectExtractorsFromEvents(requestNode != null ? requestNode.get("event") : null, extractors, uniqueness);
        return extractors;
    }

    private void collectExtractorsFromEvents(JsonNode eventsNode,
                                             List<ImportedExtractorDto> sink,
                                             Set<String> uniqueness) {
        if (eventsNode == null || !eventsNode.isArray()) {
            return;
        }

        for (JsonNode eventNode : eventsNode) {
            String listen = eventNode.has("listen") ? eventNode.get("listen").asText("") : "";
            if (!"test".equalsIgnoreCase(listen)) {
                continue;
            }

            JsonNode scriptNode = eventNode.get("script");
            JsonNode execNode = scriptNode != null ? scriptNode.get("exec") : null;
            if (execNode == null || !execNode.isArray()) {
                continue;
            }

            StringBuilder builder = new StringBuilder();
            for (JsonNode lineNode : execNode) {
                if (lineNode != null && lineNode.isTextual()) {
                    builder.append(lineNode.asText()).append('\n');
                }
            }
            collectExtractorsFromScript(builder.toString(), sink, uniqueness);
        }
    }

    private void collectExtractorsFromScript(String script,
                                             List<ImportedExtractorDto> sink,
                                             Set<String> uniqueness) {
        Set<String> responseAliases = new HashSet<>();
        responseAliases.add("data");

        Matcher aliasMatcher = POSTMAN_RESPONSE_ALIAS_PATTERN.matcher(script);
        while (aliasMatcher.find()) {
            responseAliases.add(aliasMatcher.group(1));
        }

        Matcher setMatcher = POSTMAN_SET_VARIABLE_PATTERN.matcher(script);
        while (setMatcher.find()) {
            String variableName = setMatcher.group(1);
            String expressionRaw = setMatcher.group(2) != null ? setMatcher.group(2).trim() : "";
            String normalizedExpression = normalizeExtractorExpression(expressionRaw, responseAliases);
            if (normalizedExpression == null || normalizedExpression.isBlank()) {
                continue;
            }

            addImportedExtractor(
                    sink,
                    uniqueness,
                    "Extract " + variableName,
                    "JSON_PATH",
                    normalizedExpression,
                    variableName
            );
        }
    }

    private String normalizeExtractorExpression(String expressionRaw, Set<String> responseAliases) {
        if (expressionRaw == null || expressionRaw.isBlank()) {
            return null;
        }

        String cleaned = expressionRaw.trim();
        if (cleaned.endsWith(";")) {
            cleaned = cleaned.substring(0, cleaned.length() - 1).trim();
        }

        if (cleaned.startsWith("pm.response.json()")) {
            String suffix = cleaned.substring("pm.response.json()".length());
            return suffix.isBlank() ? "$" : "$" + suffix;
        }

        for (String alias : responseAliases) {
            String prefix = alias + ".";
            if (cleaned.startsWith(prefix)) {
                return "$." + cleaned.substring(prefix.length());
            }
            if (cleaned.equals(alias)) {
                return "$";
            }
        }

        return cleaned;
    }

    private void addImportedExtractor(List<ImportedExtractorDto> sink,
                                      Set<String> uniqueness,
                                      String name,
                                      String extractorType,
                                      String expression,
                                      String targetVariableName) {
        String key = extractorType + "::" + expression + "::" + targetVariableName;
        if (!uniqueness.add(key)) {
            return;
        }

        sink.add(ImportedExtractorDto.builder()
                .name(name)
                .extractorType(extractorType)
                .expression(expression)
                .targetVariableName(targetVariableName)
                .build());
    }

    private void collectAssertionsFromEvents(JsonNode eventsNode,
                                             List<ImportedAssertionDto> sink,
                                             Set<String> uniqueness) {
        if (eventsNode == null || !eventsNode.isArray()) {
            return;
        }

        for (JsonNode eventNode : eventsNode) {
            String listen = eventNode.has("listen") ? eventNode.get("listen").asText("") : "";
            if (!"test".equalsIgnoreCase(listen)) {
                continue;
            }

            JsonNode scriptNode = eventNode.get("script");
            JsonNode execNode = scriptNode != null ? scriptNode.get("exec") : null;
            if (execNode == null || !execNode.isArray()) {
                continue;
            }

            StringBuilder builder = new StringBuilder();
            for (JsonNode lineNode : execNode) {
                if (lineNode != null && lineNode.isTextual()) {
                    builder.append(lineNode.asText()).append('\n');
                }
            }
            collectAssertionsFromScript(builder.toString(), sink, uniqueness);
        }
    }

    private void collectAssertionsFromScript(String script,
                                             List<ImportedAssertionDto> sink,
                                             Set<String> uniqueness) {
        Matcher haveStatusMatcher = POSTMAN_STATUS_HAVE_PATTERN.matcher(script);
        while (haveStatusMatcher.find()) {
            String expected = haveStatusMatcher.group(1);
            addImportedAssertion(sink, uniqueness, "Status code " + expected, "STATUS_CODE", "response.status", expected);
        }

        Matcher expectStatusMatcher = POSTMAN_STATUS_EXPECT_PATTERN.matcher(script);
        while (expectStatusMatcher.find()) {
            String expected = expectStatusMatcher.group(1);
            addImportedAssertion(sink, uniqueness, "Status code " + expected, "STATUS_CODE", "response.status", expected);
        }

        Matcher jsonBodyMatcher = POSTMAN_JSON_BODY_PATTERN.matcher(script);
        while (jsonBodyMatcher.find()) {
            String path = jsonBodyMatcher.group(1);
            String normalizedPath = (path == null || path.isBlank()) ? "$" : "$." + path.trim();
            addImportedAssertion(sink, uniqueness, "JSON path exists " + normalizedPath, "JSON_PATH_EXISTS", normalizedPath, null);
        }
    }

    private void addImportedAssertion(List<ImportedAssertionDto> sink,
                                      Set<String> uniqueness,
                                      String name,
                                      String assertionType,
                                      String expression,
                                      String expectedValue) {
        String key = assertionType + "::" + expression + "::" + Objects.toString(expectedValue, "");
        if (!uniqueness.add(key)) {
            return;
        }

        sink.add(ImportedAssertionDto.builder()
                .name(name)
                .assertionType(assertionType)
                .expression(expression)
                .expectedValue(expectedValue)
                .build());
    }

    /**
     * Parsea contenido como JSON o YAML si falla JSON.
     */
    private JsonNode parseJsonOrYaml(String content) {
        try {
            return objectMapper.readTree(content);
        } catch (Exception jsonEx) {
            try {
                Yaml yaml = new Yaml();
                Object yamlObj = yaml.load(content);
                return objectMapper.convertValue(yamlObj, JsonNode.class);
            } catch (Exception yamlEx) {
                throw new ImportFormatException("SWAGGER", "No se puede parsear como JSON ni YAML");
            }
        }
    }

    /**
     * Extrae la URL base de la especificaciÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â³n Swagger/OpenAPI.
     */
    private String extractSwaggerBaseUrl(JsonNode root, boolean isOpenApi3) {
        if (isOpenApi3) {
            // OpenAPI 3.x: servers[0].url
            if (root.has("servers") && root.get("servers").isArray() && root.get("servers").size() > 0) {
                JsonNode firstServer = root.get("servers").get(0);
                if (firstServer.has("url")) {
                    String url = firstServer.get("url").asText();
                    // Si es una URL relativa o "/" no la usamos como base
                    if (url.startsWith("http")) {
                        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
                    }
                }
            }
        } else {
            // Swagger 2.x: host + basePath
            String host = root.has("host") ? root.get("host").asText("") : "";
            String basePath = root.has("basePath") ? root.get("basePath").asText("") : "";
            String scheme = (root.has("schemes") && root.get("schemes").isArray() && root.get("schemes").size() > 0)
                    ? root.get("schemes").get(0).asText("https")
                    : "https";
            if (!host.isBlank()) {
                return scheme + "://" + host + (basePath.isBlank() ? "" : basePath);
            }
        }
        return null;
    }

    /**
     * Normaliza una URL preservando el valor completo cuando ya viene absoluta
     * o cuando contiene variables de entorno.
     */
    private String normalizePath(String url) {
        if (url == null || url.isBlank()) {
            return "/";
        }
        // Reemplazar variables Postman {{variable}} por ${variable}
        return url.replaceAll("\\{\\{([^}]+)\\}\\}", "\\${$1}").trim();
    }

    /**
     * Extrae la URL de un comando cURL.
     */
    private String extractCurlUrl(String curl) {
        // Eliminar prefijo "curl" y buscar la primera URL que no sea un argumento
        Pattern urlPattern = Pattern.compile("(?i)(https?://[^\\s'\"]+)");
        Matcher matcher = urlPattern.matcher(curl);
        if (matcher.find()) {
            return matcher.group(1);
        }
        // Fallback: buscar despuÃƒÆ’Ã†â€™Ãƒâ€šÃ‚Â©s de "curl " sin -X ni -H
        String[] parts = curl.split("\\s+");
        for (String part : parts) {
            if (!part.startsWith("-") && !part.equalsIgnoreCase("curl") && !part.isBlank()) {
                return part;
            }
        }
        return null;
    }

    /**
     * Serializa un mapa a JSON de forma segura.
     */
    private String serializeMapToJson(Map<String, String> map) {
        if (map == null || map.isEmpty()) {
            return "{}";
        }
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }

    /**
     * Construye el ImportResultDto final.
     */
    private ImportResultDto buildResult(List<ImportedStepDto> steps,
                                        List<String> warnings,
                                        List<String> omitted,
                                        int totalFound) {
        return ImportResultDto.builder()
                .importedSteps(steps)
                .warnings(warnings)
                .omittedRequests(omitted)
                .totalFound(totalFound)
                .totalImported(steps.size())
                .totalOmitted(omitted.size())
                .build();
    }
}
