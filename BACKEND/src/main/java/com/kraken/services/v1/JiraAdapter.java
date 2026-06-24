package com.kraken.services.v1;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kraken.dto.export.StepDTO;
import com.kraken.exceptions.AuthException;
import com.kraken.exceptions.PermissionException;
import com.kraken.exceptions.ProviderUnavailableException;
import com.kraken.models.TestCase;
import lombok.RequiredArgsConstructor;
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
import org.springframework.web.util.UriComponentsBuilder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class JiraAdapter implements IProviderAdapter {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(JiraAdapter.class);
    private static final String DEFAULT_JIRA_CASE_ID_FIELD = "customfield_sqai_case_id";
    private static final String DEFAULT_JIRA_STEPS_FIELD = "customfield_sqai_steps";
    private static final String DEFAULT_JIRA_EXPECTED_RESULT_FIELD = "customfield_sqai_expected_result";

    @Qualifier("exportHttpClient")
    private final RestTemplate exportHttpClient;
    private final ObjectMapper objectMapper;

    @Value("${jira.api.version:3}")
    private String jiraApiVersion = "3";

    @Value("${jira.custom-field.case-id:customfield_sqai_case_id}")
    private String jiraCaseIdField = DEFAULT_JIRA_CASE_ID_FIELD;

    @Value("${jira.custom-field.steps:customfield_sqai_steps}")
    private String jiraStepsField = DEFAULT_JIRA_STEPS_FIELD;

    @Value("${jira.custom-field.expected-result:customfield_sqai_expected_result}")
    private String jiraExpectedResultField = DEFAULT_JIRA_EXPECTED_RESULT_FIELD;

    @Value("${jira.issue-type-default-name:Task}")
    private String jiraDefaultIssueTypeName = "Task";

    @Override
    public ExportResult export(TestCase testCase,
                               Credentials credentials,
                               String project,
                               String projectKey,
                               String sprintOrFolder,
                               String workItemType) {
        // Note: workItemType parameter is accepted for interface compliance but not used in Jira
        // as Jira uses its own issue type configuration (typically "Task")
        String url = UriComponentsBuilder
            .fromHttpUrl(project)
            .path("/rest/api/" + jiraApiVersion + "/issue")
            .toUriString();

        HttpHeaders headers = buildHeaders(credentials.email(), credentials.secret());
        headers.setContentType(MediaType.APPLICATION_JSON);

        ObjectNode payload = buildIssuePayload(testCase, project, projectKey, credentials);
        String caseIdField = getCaseIdFieldName();
        // Campos sqai descartados por Jira (400) durante los reintentos. Si el issue
        // termina creándose sin ellos, NO es un éxito limpio: se reporta EXPORTED pero
        // con un warning en errorDetail para no enmascarar la pérdida de datos.
        List<String> droppedFields = new ArrayList<>();
        for (int attempt = 0; attempt < 4; attempt++) {
            HttpEntity<String> request = new HttpEntity<>(payload.toString(), headers);

            try {
                ResponseEntity<String> response = exportHttpClient.exchange(url, HttpMethod.POST, request, String.class);
                String providerCaseReference = payload.path("fields").path(caseIdField).asText(null);
                ExportResult createResult = mapSuccess(response.getBody(), providerCaseReference, droppedFields);

                // Assign issue to sprint if sprintOrFolder was provided
                if ("EXPORTED".equals(createResult.status())
                        && sprintOrFolder != null && !sprintOrFolder.isBlank()
                        && createResult.externalId() != null) {
                    assignToSprint(project, projectKey, createResult.externalId(),
                            sprintOrFolder, credentials);
                }

                return createResult;
            } catch (HttpStatusCodeException ex) {
                if (ex.getStatusCode().value() == 400) {
                    String missingField = extractMissingCustomField(ex.getResponseBodyAsString());
                    if (missingField != null && removeFieldFromPayload(payload, missingField)) {
                        droppedFields.add(missingField);
                        continue;
                    }
                    // Jira may return empty key when it doesn't recognize a field at all;
                    // try removing the first non-standard sqai custom field still in the payload.
                    String removed = removeFirstSqaiCustomField(payload);
                    if (removed != null) {
                        droppedFields.add(removed);
                        continue;
                    }
                }
                return mapError(ex.getStatusCode().value(), ex.getResponseBodyAsString());
            } catch (Exception ex) {
                return new ExportResult("EXPORT_ERROR", null, null, "provider_error", ex, null);
            }
        }

        return new ExportResult("EXPORT_ERROR", null, null, "provider_error", null, null);
    }

    private void assignToSprint(String baseUrl, String projectKey, String issueKey,
                                String sprintName, Credentials credentials) {
        try {
            String normalizedBaseUrl = baseUrl.replaceAll("/+$", "");
            HttpHeaders headers = buildHeaders(credentials.email(), credentials.secret());
            HttpEntity<Void> getRequest = new HttpEntity<>(headers);

            String boardsUrl = UriComponentsBuilder
                    .fromHttpUrl(normalizedBaseUrl + "/rest/agile/1.0/board")
                    .queryParam("projectKeyOrId", projectKey)
                    .toUriString();

            ResponseEntity<String> boardsResponse = exportHttpClient.exchange(
                    boardsUrl, HttpMethod.GET, getRequest, String.class);
            JsonNode boardsRoot = objectMapper.readTree(boardsResponse.getBody());
            JsonNode boards = boardsRoot.path("values");
            if (!boards.isArray() || boards.isEmpty()) {
                logger.warn("assignToSprint: no boards found for project {}", projectKey);
                return;
            }

            Long sprintId = null;
            for (JsonNode board : boards) {
                long boardId = board.path("id").asLong(-1);
                if (boardId < 0) continue;

                String sprintsUrl = UriComponentsBuilder
                        .fromHttpUrl(normalizedBaseUrl + "/rest/agile/1.0/board/" + boardId + "/sprint")
                        .queryParam("state", "active,future")
                        .queryParam("maxResults", 100)
                        .toUriString();

                ResponseEntity<String> sprintsResponse = exportHttpClient.exchange(
                        sprintsUrl, HttpMethod.GET, getRequest, String.class);
                JsonNode sprintValues = objectMapper.readTree(sprintsResponse.getBody()).path("values");
                if (!sprintValues.isArray()) continue;

                for (JsonNode sprint : sprintValues) {
                    String name = sprint.path("name").asText("").trim();
                    if (sprintName.equalsIgnoreCase(name)) {
                        sprintId = sprint.path("id").asLong(-1);
                        break;
                    }
                }
                if (sprintId != null && sprintId > 0) break;
            }

            if (sprintId == null || sprintId <= 0) {
                logger.warn("assignToSprint: sprint '{}' not found for project {}", sprintName, projectKey);
                return;
            }

            String moveUrl = normalizedBaseUrl + "/rest/agile/1.0/sprint/" + sprintId + "/issue";
            headers.setContentType(MediaType.APPLICATION_JSON);
            ObjectNode body = objectMapper.createObjectNode();
            body.set("issues", objectMapper.createArrayNode().add(issueKey));
            HttpEntity<String> moveRequest = new HttpEntity<>(body.toString(), headers);

            exportHttpClient.exchange(moveUrl, HttpMethod.POST, moveRequest, String.class);
            logger.info("assignToSprint: issue {} assigned to sprint '{}' (id={})", issueKey, sprintName, sprintId);
        } catch (Exception ex) {
            logger.warn("assignToSprint: failed to assign issue {} to sprint '{}': {}",
                    issueKey, sprintName, ex.getMessage());
        }
    }

    @Override
    public boolean destinationExists(String baseUrl,
                                     String projectKeyOrName,
                                     String sprintOrFolder,
                                     Credentials credentials) {
        if (sprintOrFolder == null || sprintOrFolder.isBlank()) {
            return false;
        }

        List<ProviderDestinationOption> destinations = listDestinations(
            baseUrl,
            projectKeyOrName,
            credentials,
            List.of("active", "future", "closed")
        );

        return destinations.stream()
            .filter(ProviderDestinationOption::selectable)
            .anyMatch(option -> sprintOrFolder.equalsIgnoreCase(option.name()));
    }

    @Override
    public List<ProviderDestinationOption> listDestinations(String baseUrl,
                                                            String projectKeyOrName,
                                                            Credentials credentials,
                                                            List<String> states) {
        try {
            String normalizedBaseUrl = baseUrl.replaceAll("/+$", "");
            String boardsUrl = UriComponentsBuilder
                .fromHttpUrl(normalizedBaseUrl + "/rest/agile/1.0/board")
                .queryParam("projectKeyOrId", projectKeyOrName)
                .toUriString();

            HttpEntity<Void> request = new HttpEntity<>(buildHeaders(credentials.email(), credentials.secret()));
            ResponseEntity<String> boardsResponse = exportHttpClient.exchange(boardsUrl, HttpMethod.GET, request, String.class);
            JsonNode boardsRoot = objectMapper.readTree(boardsResponse.getBody());
            JsonNode values = boardsRoot.path("values");
            if (!values.isArray() || values.isEmpty()) {
                return List.of();
            }

            List<String> normalizedStates = normalizeSprintStates(states);
            Map<String, ProviderDestinationOption> byName = new LinkedHashMap<>();
            for (JsonNode board : values) {
                long boardId = board.path("id").asLong(-1);
                if (boardId < 0) {
                    continue;
                }

                String sprintsUrl = UriComponentsBuilder
                    .fromHttpUrl(normalizedBaseUrl + "/rest/agile/1.0/board/" + boardId + "/sprint")
                    .queryParam("state", String.join(",", normalizedStates))
                    .queryParam("maxResults", 100)
                    .toUriString();

                ResponseEntity<String> sprintsResponse = exportHttpClient.exchange(sprintsUrl, HttpMethod.GET, request, String.class);
                JsonNode sprintValues = objectMapper.readTree(sprintsResponse.getBody()).path("values");
                if (!sprintValues.isArray()) {
                    continue;
                }

                for (JsonNode sprint : sprintValues) {
                    String sprintName = sprint.path("name").asText("").trim();
                    if (sprintName.isEmpty()) {
                        continue;
                    }

                    String sprintState = sprint.path("state").asText("").toLowerCase(Locale.ROOT);
                    if (!normalizedStates.contains(sprintState)) {
                        continue;
                    }

                    String key = sprintName.toLowerCase(Locale.ROOT);
                    byName.putIfAbsent(key, new ProviderDestinationOption(
                        sprint.path("id").asText(""),
                        sprintName,
                        sprintName,
                        "sprint",
                        sprintState,
                        sprintName + " (" + sprintState + ")",
                        true
                    ));
                }
            }

            if (!byName.isEmpty()) {
                return List.copyOf(byName.values());
            }

            for (JsonNode board : values) {
                long boardId = board.path("id").asLong(-1);
                if (boardId < 0) {
                    continue;
                }

                if (isBacklogEnabled(normalizedBaseUrl, boardId, request)) {
                    return List.of(new ProviderDestinationOption(
                        "backlog-" + boardId,
                        "Backlog",
                        "Backlog",
                        "backlog",
                        "active",
                        "Backlog",
                        true
                    ));
                }
            }

            return List.of();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private List<String> normalizeSprintStates(List<String> states) {
        if (states == null || states.isEmpty()) {
            return List.of("active", "future", "closed");
        }

        List<String> normalized = states.stream()
            .map(s -> s == null ? "" : s.trim().toLowerCase(Locale.ROOT))
            .filter(s -> "active".equals(s) || "future".equals(s) || "closed".equals(s))
            .distinct()
            .toList();

        if (normalized.isEmpty()) {
            return List.of("active", "future", "closed");
        }

        return normalized;
    }

    private boolean isBacklogEnabled(String normalizedBaseUrl, long boardId, HttpEntity<Void> request) {
        try {
            String backlogUrl = UriComponentsBuilder
                .fromHttpUrl(normalizedBaseUrl + "/rest/agile/1.0/board/" + boardId + "/backlog")
                .queryParam("maxResults", 1)
                .toUriString();

            ResponseEntity<String> response = exportHttpClient.exchange(backlogUrl, HttpMethod.GET, request, String.class);
            return response.getStatusCode().is2xxSuccessful();
        } catch (HttpStatusCodeException ex) {
            return false;
        }
    }

    private ExportResult mapSuccess(String body, String providerCaseReference, List<String> droppedFields) {
        // Si Jira no reconoció algún customfield sqai y se quitó del payload, el issue
        // se creó pero SIN steps/expected-result/case-id: marcamos un warning para que
        // el resultado no aparezca como un export limpio (pérdida de datos silenciosa).
        String warning = (droppedFields == null || droppedFields.isEmpty())
            ? null
            : "exported_without_fields:" + String.join(",", droppedFields);
        if (warning != null) {
            logger.warn("Jira issue created WITHOUT custom fields {} (not recognized by Jira) — case data not pushed, providerCaseRef={}",
                droppedFields, providerCaseReference);
        }
        try {
            JsonNode node = objectMapper.readTree(body == null ? "{}" : body);
            String externalId = node.path("key").asText(node.path("id").asText(null));
            String externalUrl = node.path("self").asText(null);
            return new ExportResult("EXPORTED", externalId, externalUrl, warning, null, providerCaseReference);
        } catch (Exception ex) {
            return new ExportResult("EXPORTED", null, null, warning, null, providerCaseReference);
        }
    }

    private ExportResult mapError(int statusCode, String body) {
        String lowerBody = body == null ? "" : body.toLowerCase();

        if (statusCode == 401) {
            return new ExportResult("EXPORT_FAILED_AUTH", null, null, "auth_failed", new AuthException("Jira authentication failed"), null);
        }
        if (statusCode == 403) {
            return new ExportResult("EXPORT_FAILED_PERMANENT", null, null, "forbidden", new PermissionException("Jira permission denied"), null);
        }
        if (statusCode == 503 || statusCode == 504) {
            return new ExportResult("EXPORT_ERROR", null, null, "provider_unavailable", new ProviderUnavailableException("Jira unavailable"), null);
        }
        if (statusCode == 400) {
            if (lowerBody.contains("customfield")) {
                String field = extractFieldName(body);
                return new ExportResult("EXPORT_ERROR", null, null, "custom_field_not_found:" + field, null, null);
            }
            if (lowerBody.contains("sprint")) {
                return new ExportResult("EXPORT_ERROR", null, null, "destination_no_longer_valid", null, null);
            }
            return new ExportResult("EXPORT_ERROR", null, null, "bad_request:" + compactError(body), null, null);
        }

        return new ExportResult("EXPORT_ERROR", null, null, "http_" + statusCode, null, null);
    }

    private ObjectNode buildIssuePayload(TestCase testCase,
                                         String baseUrl,
                                         String projectKey,
                                         Credentials credentials) {
        String caseIdField = getCaseIdFieldName();
        String stepsField = getStepsFieldName();
        String expectedResultField = getExpectedResultFieldName();

        ObjectNode fields = objectMapper.createObjectNode();

        ObjectNode projectNode = objectMapper.createObjectNode();
        projectNode.put("key", projectKey);
        fields.set("project", projectNode);
        fields.set("issuetype", resolveIssueType(baseUrl, projectKey, credentials));
        fields.put("summary", resolveTitle(testCase));
        fields.set("description", buildAtlassianDoc(resolveDescription(testCase)));

        ArrayNode labels = objectMapper.createArrayNode();
        labels.add("sqai-export");
        fields.set("labels", labels);

        fields.put(caseIdField, resolveExportCaseId(baseUrl, projectKey, credentials, testCase.getTestAutomationId()));
        fields.set(stepsField, buildStepsADF(testCase.getSteps()));
        fields.set(expectedResultField, buildAtlassianDoc(resolveExpectedResult(testCase)));

        ObjectNode issue = objectMapper.createObjectNode();
        issue.set("fields", fields);
        return issue;
    }

    private String resolveExportCaseId(String baseUrl,
                                       String projectKey,
                                       Credentials credentials,
                                       String requestedCaseId) {
        String requested = String.valueOf(requestedCaseId);
        try {
            if (!jiraCaseIdExists(baseUrl, projectKey, credentials, requested)) {
                return requested;
            }

            String highest = findHighestJiraCaseIdString(baseUrl, projectKey, credentials);
            // Si el ID solicitado ya existe, generar uno nuevo basado en el mayor encontrado
            if (highest != null) {
                // Si ambos son numéricos, incrementar el mayor
                try {
                    long reqNum = Long.parseLong(requested);
                    long highNum = Long.parseLong(highest);
                    long next = Math.max(reqNum, highNum) + 1;
                    return String.valueOf(next);
                } catch (NumberFormatException e) {
                    // Si no son numéricos, usar un sufijo
                    return requested + "_dup";
                }
            }
            return requested;
        } catch (Exception ex) {
            // Never block export if Jira search endpoint is unavailable.
            return requested;
        }
    }

    private boolean jiraCaseIdExists(String baseUrl,
                                     String projectKey,
                                     Credentials credentials,
                                     String requestedCaseId) {
        try {
            String normalizedBaseUrl = baseUrl.replaceAll("/+$", "");
            String fieldRef = toJqlFieldReference(getCaseIdFieldName());

            String jql = "project = \"" + escapeJql(projectKey) + "\" AND "
                + fieldRef + " = \"" + escapeJql(requestedCaseId) + "\"";

            String searchUrl = UriComponentsBuilder
                .fromHttpUrl(normalizedBaseUrl + "/rest/api/" + jiraApiVersion + "/search")
                .queryParam("jql", jql)
                .queryParam("maxResults", 1)
                .queryParam("fields", getCaseIdFieldName())
                .toUriString();

            HttpEntity<Void> request = new HttpEntity<>(buildHeaders(credentials.email(), credentials.secret()));
            ResponseEntity<String> response = exportHttpClient.exchange(searchUrl, HttpMethod.GET, request, String.class);
            JsonNode root = objectMapper.readTree(response.getBody());
            return root.path("total").asInt(0) > 0;
        } catch (Exception ex) {
            return false;
        }
    }

    private String findHighestJiraCaseIdString(String baseUrl,
                                               String projectKey,
                                               Credentials credentials) {
        try {
            String normalizedBaseUrl = baseUrl.replaceAll("/+$", "");
            String fieldRef = toJqlFieldReference(getCaseIdFieldName());

            String jql = "project = \"" + escapeJql(projectKey) + "\" AND "
                + fieldRef + " is not EMPTY ORDER BY " + fieldRef + " DESC";

            String searchUrl = UriComponentsBuilder
                .fromHttpUrl(normalizedBaseUrl + "/rest/api/" + jiraApiVersion + "/search")
                .queryParam("jql", jql)
                .queryParam("maxResults", 50)
                .queryParam("fields", getCaseIdFieldName())
                .toUriString();

            HttpEntity<Void> request = new HttpEntity<>(buildHeaders(credentials.email(), credentials.secret()));
            ResponseEntity<String> response = exportHttpClient.exchange(searchUrl, HttpMethod.GET, request, String.class);
            JsonNode issues = objectMapper.readTree(response.getBody()).path("issues");
            if (!issues.isArray()) {
                return null;
            }

            for (JsonNode issue : issues) {
                JsonNode rawValue = issue.path("fields").path(getCaseIdFieldName());
                if (rawValue != null && !rawValue.isMissingNode() && !rawValue.isNull()) {
                    return rawValue.asText();
                }
            }
            return null;
        } catch (Exception ex) {
            return null;
        }
    }

    private boolean hasNumericCustomFieldId(String fieldName) {
        return fieldName != null && fieldName.matches("customfield_\\d+");
    }

    private String toJqlFieldReference(String fieldName) {
        if (!hasNumericCustomFieldId(fieldName)) {
            return "\"" + fieldName + "\"";
        }

        String numericId = fieldName.substring("customfield_".length());
        return "cf[" + numericId + "]";
    }

    private Long toLong(JsonNode value) {
        if (value == null || value.isMissingNode() || value.isNull()) {
            return null;
        }

        if (value.isNumber()) {
            return value.longValue();
        }

        String text = value.asText("").trim();
        if (!text.matches("\\d+")) {
            return null;
        }

        try {
            return Long.parseLong(text);
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private String escapeJql(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    private ObjectNode resolveIssueType(String baseUrl, String projectKey, Credentials credentials) {
        ObjectNode fallback = objectMapper.createObjectNode();
        fallback.put("name", jiraDefaultIssueTypeName);

        try {
            String normalizedBaseUrl = baseUrl.replaceAll("/+$", "");
            String url = UriComponentsBuilder
                .fromUriString(normalizedBaseUrl + "/rest/api/" + jiraApiVersion + "/project/{projectKey}")
                .buildAndExpand(projectKey)
                .toUriString();

            HttpEntity<Void> request = new HttpEntity<>(buildHeaders(credentials.email(), credentials.secret()));
            ResponseEntity<String> response = exportHttpClient.exchange(url, HttpMethod.GET, request, String.class);
            JsonNode issueType = selectIssueType(objectMapper.readTree(response.getBody() == null ? "{}" : response.getBody()).path("issueTypes"));

            if (issueType == null) {
                return fallback;
            }

            String issueTypeId = issueType.path("id").asText("");
            if (!issueTypeId.isBlank()) {
                ObjectNode byId = objectMapper.createObjectNode();
                byId.put("id", issueTypeId);
                return byId;
            }

            String issueTypeName = issueType.path("name").asText("");
            if (!issueTypeName.isBlank()) {
                ObjectNode byName = objectMapper.createObjectNode();
                byName.put("name", issueTypeName);
                return byName;
            }
        } catch (Exception ex) {
            return fallback;
        }

        return fallback;
    }

    private JsonNode selectIssueType(JsonNode issueTypes) {
        if (!issueTypes.isArray()) {
            return null;
        }

        JsonNode firstNonSubtask = null;
        for (JsonNode issueType : issueTypes) {
            if (issueType.path("subtask").asBoolean(false)) {
                continue;
            }

            if (firstNonSubtask == null) {
                firstNonSubtask = issueType;
            }

            String untranslatedName = issueType.path("untranslatedName").asText("").toLowerCase(Locale.ROOT);
            String localizedName = issueType.path("name").asText("").toLowerCase(Locale.ROOT);
            if ("task".equals(untranslatedName) || "story".equals(untranslatedName)) {
                return issueType;
            }
            if ("task".equals(localizedName) || "tarea".equals(localizedName)
                    || "story".equals(localizedName) || "historia".equals(localizedName)) {
                return issueType;
            }
        }

        return firstNonSubtask;
    }

    private ObjectNode buildAtlassianDoc(String text) {
        ObjectNode doc = objectMapper.createObjectNode();
        doc.put("type", "doc");
        doc.put("version", 1);

        ObjectNode paragraph = objectMapper.createObjectNode();
        paragraph.put("type", "paragraph");

        ArrayNode paragraphContent = objectMapper.createArrayNode();
        ObjectNode textNode = objectMapper.createObjectNode();
        textNode.put("type", "text");
        textNode.put("text", text == null ? "" : text);
        paragraphContent.add(textNode);
        paragraph.set("content", paragraphContent);

        ArrayNode content = objectMapper.createArrayNode();
        content.add(paragraph);
        doc.set("content", content);

        return doc;
    }

    private ObjectNode buildStepsADF(String stepsJson) {
        List<StepDTO> steps = parseSteps(stepsJson);

        ObjectNode doc = objectMapper.createObjectNode();
        doc.put("type", "doc");
        doc.put("version", 1);

        ObjectNode table = objectMapper.createObjectNode();
        table.put("type", "table");

        ArrayNode rows = objectMapper.createArrayNode();
        rows.add(buildStepRow("#", "Action", "Expected Result", true));

        int index = 1;
        for (StepDTO step : steps) {
            rows.add(buildStepRow(String.valueOf(index), step.getAction(), step.getExpected_result(), false));
            index++;
        }

        table.set("content", rows);

        ArrayNode content = objectMapper.createArrayNode();
        content.add(table);
        doc.set("content", content);
        return doc;
    }

    private ObjectNode buildStepRow(String col1, String col2, String col3, boolean header) {
        ObjectNode row = objectMapper.createObjectNode();
        row.put("type", "tableRow");

        ArrayNode cells = objectMapper.createArrayNode();
        cells.add(buildCell(col1, header));
        cells.add(buildCell(col2, header));
        cells.add(buildCell(col3, header));
        row.set("content", cells);

        return row;
    }

    private ObjectNode buildCell(String text, boolean header) {
        ObjectNode cell = objectMapper.createObjectNode();
        cell.put("type", header ? "tableHeader" : "tableCell");

        ObjectNode paragraph = objectMapper.createObjectNode();
        paragraph.put("type", "paragraph");

        ObjectNode textNode = objectMapper.createObjectNode();
        textNode.put("type", "text");
        textNode.put("text", text == null ? "" : text);

        ArrayNode paragraphContent = objectMapper.createArrayNode();
        paragraphContent.add(textNode);
        paragraph.set("content", paragraphContent);

        ArrayNode content = objectMapper.createArrayNode();
        content.add(paragraph);
        cell.set("content", content);

        return cell;
    }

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

    private String resolveExpectedResult(TestCase testCase) {
        return readTextFromAttributes(testCase, "expected_result", "expectedResult", "resultado_esperado")
            .orElse("");
    }

    private java.util.Optional<String> readTextFromAttributes(TestCase testCase, String... keys) {
        if (testCase.getAttributes() == null || testCase.getAttributes().isBlank()) {
            return java.util.Optional.empty();
        }

        try {
            JsonNode root = objectMapper.readTree(testCase.getAttributes());
            for (String key : keys) {
                JsonNode node = root.path(key);
                if (!node.isMissingNode() && !node.asText().isBlank()) {
                    return java.util.Optional.of(node.asText());
                }
            }
        } catch (Exception ex) {
            return java.util.Optional.empty();
        }

        return java.util.Optional.empty();
    }

    private String extractFieldName(String body) {
        if (body == null || body.isBlank()) {
            return "unknown";
        }

        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode errors = root.path("errors");
            if (errors.isObject()) {
                java.util.Iterator<String> it = errors.fieldNames();
                if (it.hasNext()) {
                    return it.next();
                }
            }
        } catch (Exception ex) {
            return "unknown";
        }

        return "unknown";
    }

    private String extractMissingCustomField(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }

        try {
            JsonNode root = objectMapper.readTree(body);
            JsonNode errors = root.path("errors");
            if (!errors.isObject()) {
                return null;
            }

            java.util.Iterator<String> fieldNames = errors.fieldNames();
            while (fieldNames.hasNext()) {
                String fieldName = fieldNames.next();
                if (fieldName.startsWith("customfield_")) {
                    return fieldName;
                }
            }
        } catch (Exception ex) {
            return null;
        }

        return null;
    }

    private boolean removeFieldFromPayload(ObjectNode payload, String fieldName) {
        JsonNode fieldsNode = payload.path("fields");
        if (!(fieldsNode instanceof ObjectNode fieldsObject) || !fieldsObject.has(fieldName)) {
            return false;
        }

        fieldsObject.remove(fieldName);
        return true;
    }

    /**
     * Removes the first non-standard custom field (sqai_*) still present in the payload.
     * Used when Jira returns an error with empty key, meaning it doesn't recognise the field at all.
     *
     * @return el nombre del campo removido, o {@code null} si no había ninguno (para
     *         registrar qué se descartó y reflejarlo en el resultado del export).
     */
    private String removeFirstSqaiCustomField(ObjectNode payload) {
        JsonNode fieldsNode = payload.path("fields");
        if (!(fieldsNode instanceof ObjectNode fieldsObject)) {
            return null;
        }

        for (String candidate : List.of(getExpectedResultFieldName(), getStepsFieldName(), getCaseIdFieldName())) {
            if (fieldsObject.has(candidate)) {
                fieldsObject.remove(candidate);
                return candidate;
            }
        }
        return null;
    }

    private String getCaseIdFieldName() {
        return sanitizeCustomFieldName(jiraCaseIdField, DEFAULT_JIRA_CASE_ID_FIELD);
    }

    private String getStepsFieldName() {
        return sanitizeCustomFieldName(jiraStepsField, DEFAULT_JIRA_STEPS_FIELD);
    }

    private String getExpectedResultFieldName() {
        return sanitizeCustomFieldName(jiraExpectedResultField, DEFAULT_JIRA_EXPECTED_RESULT_FIELD);
    }

    private String sanitizeCustomFieldName(String configuredValue, String fallback) {
        if (configuredValue == null || configuredValue.isBlank()) {
            return fallback;
        }
        return configuredValue.trim();
    }

    private String compactError(String body) {
        if (body == null || body.isBlank()) {
            return "unknown";
        }
        return body.replaceAll("\\s+", " ").trim();
    }

    private HttpHeaders buildHeaders(String email, String secret) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));

        String raw = (email == null ? "" : email) + ":" + secret;
        String basic = Base64.getEncoder().encodeToString(raw.getBytes(StandardCharsets.UTF_8));
        headers.set(HttpHeaders.AUTHORIZATION, "Basic " + basic);
        return headers;
    }
}
