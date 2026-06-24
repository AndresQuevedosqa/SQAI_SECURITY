package com.kraken.services.v1;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.kraken.dto.export.StepDTO;
import com.kraken.exceptions.AuthException;
import com.kraken.exceptions.PermissionException;
import com.kraken.exceptions.ProviderUnavailableException;
import com.kraken.models.TestCase;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;

import java.net.URI;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AzureDevOpsAdapter implements IProviderAdapter {

    private static final Logger logger = LoggerFactory.getLogger(AzureDevOpsAdapter.class);

    @Qualifier("exportHttpClient")
    private final RestTemplate exportHttpClient;
    private final ObjectMapper objectMapper;

    @Value("${azure.devops.api.version:7.1}")
    private String apiVersion = "7.1";

    @Override
    public ExportResult export(TestCase testCase,
            Credentials credentials,
            String baseUrl,
            String projectKey,
            String sprintOrFolder,
            String workItemType) {
        String normalizedBaseUrl = baseUrl.replaceAll("/+$", "");

        // If baseUrl already ends with the project name, strip it to avoid duplication.
        String projectSegment = "/" + projectKey;
        String baseForApi;
        if (normalizedBaseUrl.endsWith(projectSegment)
                || normalizedBaseUrl.endsWith(projectSegment.replace(" ", "%20"))) {
            baseForApi = normalizedBaseUrl;
        } else {
            baseForApi = normalizedBaseUrl + "/" + projectKey;
        }

        // Determine work item type — defaults to Test Case if not specified
        String effectiveWorkItemType = workItemType != null && !workItemType.isBlank()
                ? workItemType.trim()
                : "Test Case";

        logger.debug("Azure export — baseUrl='{}', project='{}', workItemType='{}', resolved API base='{}'",
                baseUrl, projectKey, effectiveWorkItemType, baseForApi);

        ExportResult createResult = createWorkItem(testCase, credentials, baseForApi, effectiveWorkItemType,
                sprintOrFolder);
        if (!"EXPORTED".equals(createResult.status())) {
            return createResult;
        }

        return createResult;
    }

    /**
     * Creates a work item with the specified type, including IterationPath if
     * sprint was provided.
     * Uses retry logic to strip unrecognised custom fields on 400 errors.
     */
    private ExportResult createWorkItem(TestCase testCase,
            Credentials credentials,
            String baseForApi,
            String workItemType,
            String sprintOrFolder) {
        String typeSegment = workItemType.replace(" ", "%20");
        String url = baseForApi + "/_apis/wit/workitems/$" + typeSegment + "?api-version=" + apiVersion;

        logger.debug("Azure create work item URL: {} [type={}]", url, workItemType);

        HttpHeaders headers = buildHeaders(credentials.secret());
        headers.setContentType(MediaType.valueOf("application/json-patch+json"));
        String resolvedIterationPath = resolveIterationPath(baseForApi, sprintOrFolder, credentials);

        if (sprintOrFolder != null && !sprintOrFolder.isBlank()) {
            logger.info("Resolved iteration path from '{}' to '{}'", sprintOrFolder, resolvedIterationPath);
        }

        List<JsonNode> ops = buildPatchOperations(testCase, resolvedIterationPath);

        for (int attempt = 0; attempt < 3; attempt++) {
            ArrayNode payload = objectMapper.createArrayNode();
            ops.forEach(payload::add);

            HttpEntity<String> request = new HttpEntity<>(payload.toString(), headers);
            try {
                ResponseEntity<String> response = exportHttpClient.exchange(
                        URI.create(url), HttpMethod.POST, request, String.class);
                return mapSuccess(response.getBody());
            } catch (HttpStatusCodeException ex) {
                int status = ex.getStatusCode().value();
                String body = ex.getResponseBodyAsString();
                if (status == 400 && removeFirstUnrecognisedField(ops, body)) {
                    logger.info("Removed unrecognised custom field from Azure payload, retrying (attempt {})",
                            attempt + 1);
                    continue;
                }
                return mapError(status, body);
            } catch (Exception ex) {
                return new ExportResult("EXPORT_ERROR", null, null, "provider_error", ex, null);
            }
        }

        return new ExportResult("EXPORT_ERROR", null, null, "max_retries_exhausted", null, null);
    }

    /**
     * Resolves the iteration path from various input formats.
     * Azure accepts paths in the format "ProjectName\SprintName" or similar.
     * This method ensures the path is in a format Azure will accept.
     */
    private String resolveIterationPath(String baseForApi, String sprintOrFolder, Credentials credentials) {
        if (sprintOrFolder == null || sprintOrFolder.isBlank()) {
            return null;
        }
        if (!sprintOrFolder.contains("\\")) {
            logger.debug("Sprint input '{}' has no backslashes, querying Azure classification nodes", sprintOrFolder);
            String fullPath = findIterationPath(baseForApi, sprintOrFolder, credentials);
            if (fullPath != null) {
                String iterationPath = toWorkItemIterationPath(fullPath);
                logger.debug("Found full path from Azure: '{}', converted to IterationPath: '{}'", fullPath,
                        iterationPath);
                return iterationPath;
            }
            logger.warn("Could not find '{}' in Azure classification nodes, will attempt to use as-is", sprintOrFolder);
            return sprintOrFolder;
        }
        String iterationPath = toWorkItemIterationPath(sprintOrFolder);
        logger.debug("Sprint input '{}' converted to IterationPath: '{}'", sprintOrFolder, iterationPath);
        return iterationPath;
    }

    /**
     * Assigns the IterationPath on an existing work item. Resolves the full
     * iteration path
     * from Azure's classification nodes API first.
     * Failures here are logged but do NOT fail the export — the work item was
     * already created.
     */
    private void assignIterationPath(String workItemId,
            Credentials credentials,
            String baseForApi,
            String sprintOrFolder) {
        try {
            String rawPath = findIterationPath(baseForApi, sprintOrFolder, credentials);
            logger.debug("Found raw iteration path for sprint '{}': {}", sprintOrFolder, rawPath);

            String iterationPath;
            if (rawPath != null) {
                iterationPath = toWorkItemIterationPath(rawPath);
                logger.debug("Converted raw path '{}' to IterationPath: '{}'", rawPath, iterationPath);
            } else {
                // Fallback: construct ProjectName\SprintName from baseForApi
                String projectName = extractProjectFromBaseForApi(baseForApi);
                iterationPath = projectName + "\\" + sprintOrFolder;
                logger.debug("Using constructed fallback iteration path: {}", iterationPath);
            }

            String patchUrl = baseForApi + "/_apis/wit/workitems/" + workItemId
                    + "?api-version=" + apiVersion;

            HttpHeaders headers = buildHeaders(credentials.secret());
            headers.setContentType(MediaType.valueOf("application/json-patch+json"));

            ArrayNode patchOps = objectMapper.createArrayNode();
            patchOps.add(operation("/fields/System.IterationPath", iterationPath));

            logger.debug("Assigning iteration path '{}' to work item {}", iterationPath, workItemId);
            HttpEntity<String> patchRequest = new HttpEntity<>(patchOps.toString(), headers);

            try {
                ResponseEntity<String> patchResponse = exportHttpClient.exchange(URI.create(patchUrl), HttpMethod.PATCH,
                        patchRequest, String.class);
                if (patchResponse.getStatusCode().is2xxSuccessful()) {
                    logger.info("Successfully assigned iteration '{}' to work item {}", iterationPath, workItemId);
                } else {
                    logger.warn("Failed to assign iteration '{}' to work item {}: HTTP {}",
                            iterationPath, workItemId, patchResponse.getStatusCode());
                }
            } catch (Exception patchEx) {
                String patchError = patchEx.getMessage() != null ? patchEx.getMessage().toLowerCase() : "";
                if (patchError.contains("invalid http method") || patchError.contains("patch")) {
                    logger.debug(
                            "PATCH not supported by RestTemplate, attempting PUT fallback for iteration assignment");
                    try {
                        ResponseEntity<String> putResponse = exportHttpClient.exchange(URI.create(patchUrl),
                                HttpMethod.PUT, patchRequest, String.class);
                        if (putResponse.getStatusCode().is2xxSuccessful()) {
                            logger.info("Successfully assigned iteration '{}' to work item {} (via PUT fallback)",
                                    iterationPath, workItemId);
                        } else {
                            logger.warn("PUT fallback also failed for iteration '{}' on work item {}: HTTP {}",
                                    iterationPath, workItemId, putResponse.getStatusCode());
                        }
                    } catch (Exception putEx) {
                        logger.warn("Could not assign iteration '{}' to work item {} (both PATCH and PUT failed): {}",
                                sprintOrFolder, workItemId, putEx.getMessage());
                    }
                } else {
                    throw patchEx;
                }
            }
        } catch (HttpStatusCodeException ex) {
            logger.warn("HTTP error assigning iteration '{}' to work item {}: {} - {}",
                    sprintOrFolder, workItemId, ex.getStatusCode(), ex.getResponseBodyAsString());
        } catch (Exception ex) {
            logger.warn("Could not assign iteration '{}' to work item {}: {}",
                    sprintOrFolder, workItemId, ex.getMessage());
        }
    }

    /**
     * Queries Azure classification nodes to find the full iteration path matching
     * the sprint name.
     * Returns the path as it appears in Azure (e.g. "\Sqai\Iteration\Sprint 1")
     */
    private String findIterationPath(String baseForApi,
            String sprintName,
            Credentials credentials) {
        try {
            String url = baseForApi + "/_apis/wit/classificationnodes/iterations"
                    + "?$depth=10&api-version=" + apiVersion;

            logger.debug("Querying classification nodes: URL={}, searchingFor={}", url, sprintName);

            HttpEntity<Void> request = new HttpEntity<>(buildHeaders(credentials.secret()));
            ResponseEntity<String> response = exportHttpClient.exchange(URI.create(url), HttpMethod.GET, request,
                    String.class);

            if (!response.getStatusCode().is2xxSuccessful()) {
                logger.error("Classification nodes API returned error: {}", response.getStatusCode());
                return null;
            }

            JsonNode root = objectMapper.readTree(response.getBody());
            logger.debug("Classification nodes API response (first 500 chars): {}",
                    response.getBody().substring(0, Math.min(500, response.getBody().length())));

            JsonNode searchRoot = root;
            if (root.has("value")) {
                JsonNode valueArray = root.path("value");
                if (valueArray.isArray() && valueArray.size() > 0) {
                    searchRoot = valueArray.get(0);
                    logger.debug("Using first element from 'value' array");
                }
            }

            logger.debug("Searching for iteration '{}' in classification nodes", sprintName);
            String found = extractIterationPath(searchRoot, sprintName);
            if (found != null) {
                String displayPath = normalizeIterationPathForDisplay(found);
                logger.info("Successfully found iteration path '{}' (internal: '{}') for sprint '{}'", displayPath,
                        found, sprintName);
                return found;
            }
        } catch (Exception ex) {
            logger.error("Could not query iteration nodes for sprint '{}': {}", sprintName, ex.getMessage(), ex);
        }
        return null;
    }

    /**
     * Recursively searches the iteration tree for a node matching the sprint name.
     * Returns the full path as stored in Azure (e.g. "\Sqai\Iteration\Sprint 1")
     * 
     */
    private String extractIterationPath(JsonNode node, String sprintName) {
        if (node == null || node.isMissingNode()) {
            logger.trace("Node is null or missing");
            return null;
        }

        String name = node.path("name").asText("");
        String path = node.path("path").asText("");
        String nodeId = node.path("id").asText("");
        if (sprintName.equalsIgnoreCase(name)) {
            logger.info("Found matching sprint '{}' — Azure path='{}' (length={}), id='{}'",
                    name, path, path.length(), nodeId);
            return path;
        }

        // Search in children
        JsonNode children = node.path("children");
        if (children.isArray()) {
            logger.trace("Node has {} children, searching recursively", children.size());
            for (int i = 0; i < children.size(); i++) {
                JsonNode child = children.get(i);
                String result = extractIterationPath(child, sprintName);
                if (result != null) {
                    return result;
                }
            }
        } else {
            logger.trace("Node has no children");
        }
        return null;
    }

    // ──────────────────────────────────────────────────────────────────────
    // Payload building
    // ──────────────────────────────────────────────────────────────────────

    private List<JsonNode> buildPatchOperations(TestCase testCase, String resolvedIterationPath) {
        String title = resolveTitle(testCase);
        String description = resolveDescription(testCase);
        String stepsXml = buildAzureStepsXML(testCase.getSteps());

        List<JsonNode> ops = new ArrayList<>();
        ops.add(operation("/fields/System.Title", title));
        ops.add(operation("/fields/System.Description", description));
        ops.add(operation("/fields/System.Tags", "sqai-export"));
        if (resolvedIterationPath != null && !resolvedIterationPath.isBlank()) {
            logger.info("Adding IterationPath to work item creation: '{}' (length={})",
                    resolvedIterationPath, resolvedIterationPath.length());
            ops.add(operation("/fields/System.IterationPath", resolvedIterationPath));
        }

        if (stepsXml != null && !stepsXml.equals("<steps id=\"0\" last=\"0\"></steps>")) {
            ops.add(operation("/fields/Microsoft.VSTS.TCM.Steps", stepsXml));
        }

        ops.add(operation("/fields/Custom.SQAiCaseId", String.valueOf(testCase.getTestAutomationId())));

        return ops;
    }

    /**
     * Attempts to identify and remove a custom field that Azure rejected.
     * Returns true if a field was removed (caller should retry).
     */
    private boolean removeFirstUnrecognisedField(List<JsonNode> ops, String errorBody) {
        String lowerBody = errorBody == null ? "" : errorBody.toLowerCase();

        // First pass: find the specific field mentioned in the error.
        for (int i = ops.size() - 1; i >= 0; i--) {
            String path = ops.get(i).path("path").asText("");
            String fieldRef = path.replace("/fields/", "").toLowerCase();
            if (!fieldRef.isEmpty() && lowerBody.contains(fieldRef)) {
                ops.remove(i);
                return true;
            }
        }

        // Second pass: remove any Custom.* field still in the payload.
        for (int i = ops.size() - 1; i >= 0; i--) {
            String path = ops.get(i).path("path").asText("");
            if (path.startsWith("/fields/Custom.")) {
                ops.remove(i);
                return true;
            }
        }

        return false;
    }

    private JsonNode operation(String path, String value) {
        var node = objectMapper.createObjectNode();
        node.put("op", "add");
        node.put("path", path);
        node.put("value", value == null ? "" : value);
        return node;
    }

    // ──────────────────────────────────────────────────────────────────────
    // Steps XML builder
    // ──────────────────────────────────────────────────────────────────────

    String buildAzureStepsXML(String stepsJson) {
        List<StepDTO> steps = parseSteps(stepsJson);
        StringBuilder xml = new StringBuilder();
        xml.append("<steps id=\"0\" last=\"").append(steps.size()).append("\">");

        int index = 1;
        for (StepDTO step : steps) {
            xml.append("<step id=\"").append(index).append("\" type=\"ActionStep\">");
            xml.append("<parameterizedString isformatted=\"true\">")
                    .append(escapeXml(step.getAction()))
                    .append("</parameterizedString>");
            xml.append("<parameterizedString isformatted=\"true\">")
                    .append(escapeXml(step.getExpected_result()))
                    .append("</parameterizedString>");
            xml.append("</step>");
            index++;
        }

        xml.append("</steps>");
        return xml.toString();
    }

    String escapeXml(String text) {
        if (text == null) {
            return "";
        }

        return text
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    // ──────────────────────────────────────────────────────────────────────
    // Destination validation
    // ──────────────────────────────────────────────────────────────────────

    @Override
    public boolean destinationExists(String baseUrl,
            String projectKeyOrName,
            String sprintOrFolder,
            Credentials credentials) {
        if (sprintOrFolder == null || sprintOrFolder.isBlank()) {
            return false;
        }

        try {
            String baseForApi = resolveBaseForApi(baseUrl, projectKeyOrName);
            String url = baseForApi + "/_apis/wit/classificationnodes/iterations"
                    + "?$depth=10&api-version=" + apiVersion;

            HttpEntity<Void> request = new HttpEntity<>(buildHeaders(credentials.secret()));
            ResponseEntity<String> response = exportHttpClient.exchange(
                    URI.create(url), HttpMethod.GET, request, String.class);

            JsonNode root = objectMapper.readTree(response.getBody());
            return containsIteration(root, sprintOrFolder);
        } catch (Exception ex) {
            return false;
        }
    }

    @Override
    public List<ProviderDestinationOption> listDestinations(String baseUrl,
            String projectKeyOrName,
            Credentials credentials,
            List<String> states) {
        try {
            String baseForApi = resolveBaseForApi(baseUrl, projectKeyOrName);
            String url = baseForApi + "/_apis/wit/classificationnodes/iterations"
                    + "?$depth=10&api-version=" + apiVersion;

            HttpEntity<Void> request = new HttpEntity<>(buildHeaders(credentials.secret()));
            ResponseEntity<String> response = exportHttpClient.exchange(
                    URI.create(url), HttpMethod.GET, request, String.class);
            JsonNode root = objectMapper.readTree(response.getBody());

            Map<String, ProviderDestinationOption> byPath = new LinkedHashMap<>();
            collectIterationOptions(root, byPath);
            return List.copyOf(byPath.values());
        } catch (Exception ex) {
            return List.of();
        }
    }

    // ──────────────────────────────────────────────────────────────────────
    // Response mapping
    // ──────────────────────────────────────────────────────────────────────

    private ExportResult mapSuccess(String body) {
        try {
            JsonNode node = objectMapper.readTree(body == null ? "{}" : body);
            String externalId = node.path("id").asText(null);
            String externalUrl = Optional.ofNullable(node.path("_links").path("html").path("href").asText(null))
                    .orElse(node.path("url").asText(null));
            return new ExportResult("EXPORTED", externalId, externalUrl, null, null, null);
        } catch (Exception ex) {
            return new ExportResult("EXPORTED", null, null, null, null, null);
        }
    }

    private ExportResult mapError(int statusCode, String body) {
        String lowerBody = body == null ? "" : body.toLowerCase();

        if (statusCode == 401) {
            return new ExportResult("EXPORT_FAILED_AUTH", null, null, "auth_failed",
                    new AuthException("Azure DevOps authentication failed"), null);
        }
        if (statusCode == 403) {
            return new ExportResult("EXPORT_FAILED_PERMANENT", null, null, "forbidden",
                    new PermissionException("Azure DevOps permission denied"), null);
        }
        if (statusCode == 503 || statusCode == 504) {
            return new ExportResult("EXPORT_ERROR", null, null, "provider_unavailable",
                    new ProviderUnavailableException("Azure DevOps unavailable"), null);
        }
        if (statusCode == 400) {
            if (lowerBody.contains("iteration") || lowerBody.contains("areapath") || lowerBody.contains("area path")) {
                return new ExportResult("EXPORT_ERROR", null, null,
                        "destination_no_longer_valid:" + compactError(body), null, null);
            }
            return new ExportResult("EXPORT_ERROR", null, null, "bad_request:" + compactError(body), null, null);
        }

        return new ExportResult("EXPORT_ERROR", null, null, "http_" + statusCode + ":" + compactError(body), null,
                null);
    }

    private String compactError(String body) {
        if (body == null || body.isBlank()) {
            return "unknown";
        }
        String compact = body.replaceAll("\\s+", " ").trim();
        return compact.length() > 500 ? compact.substring(0, 500) : compact;
    }

    // ──────────────────────────────────────────────────────────────────────
    // Helpers
    // ──────────────────────────────────────────────────────────────────────

    private List<StepDTO> parseSteps(String stepsJson) {
        if (stepsJson == null || stepsJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(stepsJson, new TypeReference<List<StepDTO>>() {
            });
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String resolveTitle(TestCase testCase) {
        return readTextFromAttributes(testCase, "title", "test_case_title", "name", "testCase")
            .orElse("SQAi Test Case " + testCase.getTestAutomationId());
    }

    private String resolveDescription(TestCase testCase) {
        return readTextFromAttributes(testCase, "description", "test_case_description", "objective")
                .orElse("");
    }

    private Optional<String> readTextFromAttributes(TestCase testCase, String... keys) {
        if (testCase.getAttributes() == null || testCase.getAttributes().isBlank()) {
            return Optional.empty();
        }

        try {
            JsonNode root = objectMapper.readTree(testCase.getAttributes());
            for (String key : keys) {
                JsonNode node = root.path(key);
                if (!node.isMissingNode() && !node.asText().isBlank()) {
                    return Optional.of(node.asText());
                }
            }
        } catch (Exception ex) {
            return Optional.empty();
        }

        return Optional.empty();
    }

    private boolean containsIteration(JsonNode node, String sprintOrFolder) {
        if (node == null || node.isMissingNode()) {
            return false;
        }

        String name = node.path("name").asText("");
        String path = node.path("path").asText("");
        String normalizedPath = normalizeIterationPathForDisplay(path);
        String normalizedSearch = normalizeIterationPathForDisplay(sprintOrFolder);

        if (sprintOrFolder.equalsIgnoreCase(name)
                || sprintOrFolder.equalsIgnoreCase(path)
                || normalizedSearch.equalsIgnoreCase(normalizedPath)) {
            return true;
        }

        JsonNode children = node.path("children");
        if (children.isArray()) {
            for (JsonNode child : children) {
                if (containsIteration(child, sprintOrFolder)) {
                    return true;
                }
            }
        }

        return false;
    }

    private void collectIterationOptions(JsonNode node, Map<String, ProviderDestinationOption> byPath) {
        if (node == null || node.isMissingNode()) {
            return;
        }

        String path = node.path("path").asText("").trim();
        String name = node.path("name").asText("").trim();
        if (!path.isEmpty() && !name.isEmpty()) {
            String displayPath = normalizeIterationPathForDisplay(path);
            byPath.putIfAbsent(path.toLowerCase(), new ProviderDestinationOption(
                    path,
                    name,
                    path,
                    "iteration",
                    null,
                    displayPath,
                    true));
        }

        JsonNode children = node.path("children");
        if (children.isArray()) {
            for (JsonNode child : children) {
                collectIterationOptions(child, byPath);
            }
        }
    }

    private HttpHeaders buildHeaders(String secret) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));

        String raw = ":" + secret;
        String basic = Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        headers.set(HttpHeaders.AUTHORIZATION, "Basic " + basic);
        return headers;
    }

    /**
     * Builds the API base URL ({org}/{project}) handling the case where
     * baseUrl already contains the project name (e.g. user stored
     * "https://dev.azure.com/MyOrg/MyProject" instead of
     * "https://dev.azure.com/MyOrg").
     */
    private String resolveBaseForApi(String baseUrl, String project) {
        String normalized = baseUrl.replaceAll("/+$", "");
        String projectSegment = "/" + project;
        if (normalized.endsWith(projectSegment)
                || normalized.endsWith(projectSegment.replace(" ", "%20"))) {
            return normalized;
        }
        return normalized + "/" + project;
    }

    /**
     * Extracts the project name from a baseForApi URL.
     * E.g. "https://dev.azure.com/OrgName/Sqai" → "Sqai"
     */
    private String extractProjectFromBaseForApi(String baseForApi) {
        String normalized = baseForApi.replaceAll("/+$", "");
        int lastSlash = normalized.lastIndexOf('/');
        if (lastSlash >= 0 && lastSlash < normalized.length() - 1) {
            return normalized.substring(lastSlash + 1);
        }
        return normalized;
    }

    /**
     * Normalizes an iteration path for display by removing the "Iteration"
     * hierarchy segment.
     * For Azure DevOps, classification nodes include "Iteration" as a hierarchy
     * level.
     * This is used only for display/UI purposes; internal work item creation uses
     * the full path.
     */
    private String normalizeIterationPathForDisplay(String path) {
        if (path == null || path.isBlank()) {
            return path;
        }
        return path.replace("\\Iteration\\", "\\");
    }

    /**
     * Converts an Azure DevOps classification node path to the format accepted by
     * System.IterationPath.
     */
    private String toWorkItemIterationPath(String classificationNodePath) {
        if (classificationNodePath == null || classificationNodePath.isBlank()) {
            return classificationNodePath;
        }
        // Remove the "\Iteration\" hierarchy segment (classification type marker)
        String result = classificationNodePath.replace("\\Iteration\\", "\\");
        // Also handle "\Iteration" at the end (root iteration node)
        if (result.endsWith("\\Iteration")) {
            result = result.substring(0, result.length() - "\\Iteration".length());
        }
        // Remove leading backslash — System.IterationPath uses "Project\Sprint" format
        if (result.startsWith("\\")) {
            result = result.substring(1);
        }
        return result;
    }

    /**
     * Extracts the sprint name from a path or returns the input as-is if it's
     * already a name.
     * This handles both full paths and display paths (with or without "Iteration"
     * segment).
     */
    private String extractSprintName(String sprintOrFolder) {
        if (sprintOrFolder == null || sprintOrFolder.isBlank()) {
            return sprintOrFolder;
        }
        // If it contains backslashes, extract the last segment (the sprint name)
        if (sprintOrFolder.contains("\\")) {
            String[] parts = sprintOrFolder.split("\\\\");
            String extracted = parts.length > 0 ? parts[parts.length - 1].trim() : sprintOrFolder;
            logger.debug("Extracted sprint name '{}' from path '{}'", extracted, sprintOrFolder);
            return extracted;
        }
        return sprintOrFolder;
    }

    /**
     * Reconstructs or normalizes iteration path for Azure DevOps compatibility.
     * Azure can accept paths in various formats depending on organization
     * configuration:
     * 
     * This method ensures the path starts with \ if needed.
     */
    private String reconstructIterationPath(String path) {
        if (path == null || path.isBlank()) {
            return path;
        }

        // Ensure it starts with a backslash for Azure compatibility
        if (!path.startsWith("\\")) {
            return "\\" + path;
        }

        return path;
    }
}
