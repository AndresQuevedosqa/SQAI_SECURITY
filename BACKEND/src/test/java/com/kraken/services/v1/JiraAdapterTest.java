package com.kraken.services.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.models.TestCase;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JiraAdapterTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void export_buildsMappedPayloadAndReturnsExported() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        server = startServer("/rest/api/3/issue", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 201, "{\"id\":\"10001\",\"key\":\"PRJ-7\",\"self\":\"https://jira.local/rest/api/3/issue/10001\"}");
        });

        JiraAdapter adapter = new JiraAdapter(newRestTemplate(), new ObjectMapper());

        TestCase testCase = TestCase.builder()
            .testAutomationId("77")
            .attributes("{\"title\":\"Login case\",\"description\":\"Validate login\",\"expected_result\":\"User gets dashboard\"}")
            .steps("[{\"action\":\"Open login\",\"expected_result\":\"Login page shown\"},{\"action\":\"Submit credentials\",\"expected_result\":\"Dashboard shown\"}]")
            .build();

        ExportResult result = adapter.export(testCase, new Credentials("token", "qa@company.com"), baseUrl(), "PRJ", "Sprint 1", null);

        assertEquals("EXPORTED", result.status());
        assertEquals("PRJ-7", result.externalId());

        JsonNode root = new ObjectMapper().readTree(requestBody.get());
        JsonNode fields = root.path("fields");
        assertEquals("PRJ", fields.path("project").path("key").asText());
        assertEquals("Task", fields.path("issuetype").path("name").asText());
        assertEquals("Login case", fields.path("summary").asText());
        assertEquals("77", fields.path("customfield_sqai_case_id").asText());
        assertEquals("doc", fields.path("customfield_sqai_steps").path("type").asText());
        assertEquals(3, fields.path("customfield_sqai_steps").path("content").get(0).path("content").size());
    }

    @Test
    void export_resolvesProjectIssueTypeAndUsesItsId() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/rest/api/3/project/PRJ", exchange ->
            respond(exchange, 200, "{" +
                "\"issueTypes\":[" +
                "{\"id\":\"10001\",\"name\":\"Epic\",\"untranslatedName\":\"Epic\",\"subtask\":false}," +
                "{\"id\":\"10003\",\"name\":\"Tarea\",\"untranslatedName\":\"Task\",\"subtask\":false}" +
                "]}")
        );
        server.createContext("/rest/api/3/issue", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 201, "{\"id\":\"10001\",\"key\":\"PRJ-7\",\"self\":\"https://jira.local/rest/api/3/issue/10001\"}");
        });
        server.start();

        JiraAdapter adapter = new JiraAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder().testAutomationId("77").attributes("{\"title\":\"Login case\"}").steps("[]").build();

        ExportResult result = adapter.export(testCase, new Credentials("token", "qa@company.com"), baseUrl(), "PRJ", "Sprint 1", null);

        assertEquals("EXPORTED", result.status());
        JsonNode fields = new ObjectMapper().readTree(requestBody.get()).path("fields");
        assertEquals("10003", fields.path("issuetype").path("id").asText());
    }

    @Test
    void export_http400CustomField_returnsCustomFieldErrorCode() throws Exception {
        server = startServer("/rest/api/3/issue", exchange ->
            respond(exchange, 400, "{\"errors\":{\"customfield_sqai_steps\":\"Field not found\"}}")
        );

        JiraAdapter adapter = new JiraAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder().testAutomationId("1").attributes("{}").steps("[]").build();

        ExportResult result = adapter.export(testCase, new Credentials("token", "qa@company.com"), baseUrl(), "PRJ", "Sprint 1", null);

        assertEquals("EXPORT_ERROR", result.status());
        assertEquals("custom_field_not_found:customfield_sqai_steps", result.errorDetail());
    }

    @Test
    void export_retriesWithoutMissingCustomField_andSucceeds() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        AtomicInteger attempt = new AtomicInteger();
        server = startServer("/rest/api/3/issue", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            if (attempt.getAndIncrement() == 0) {
                respond(exchange, 400, "{\"errors\":{\"customfield_sqai_expected_result\":\"Field not found\"}}");
                return;
            }

            respond(exchange, 201, "{\"id\":\"10002\",\"key\":\"PRJ-8\",\"self\":\"https://jira.local/rest/api/3/issue/10002\"}");
        });

        JiraAdapter adapter = new JiraAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder()
            .testAutomationId("88")
            .attributes("{\"title\":\"Retry case\",\"expected_result\":\"Expected\"}")
            .steps("[]")
            .build();

        ExportResult result = adapter.export(testCase, new Credentials("token", "qa@company.com"), baseUrl(), "PRJ", "Sprint 2", null);

        assertEquals("EXPORTED", result.status());
        JsonNode fields = new ObjectMapper().readTree(requestBody.get()).path("fields");
        assertTrue(fields.path("customfield_sqai_expected_result").isMissingNode());
    }

    @Test
    void export_http400SprintMessage_returnsDestinationInvalid() throws Exception {
        server = startServer("/rest/api/3/issue", exchange ->
            respond(exchange, 400, "{\"errorMessages\":[\"Sprint not found\"]}")
        );

        JiraAdapter adapter = new JiraAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder().testAutomationId("2").attributes("{}").steps("[]").build();

        ExportResult result = adapter.export(testCase, new Credentials("token", "qa@company.com"), baseUrl(), "PRJ", "Sprint X", null);

        assertEquals("EXPORT_ERROR", result.status());
        assertEquals("destination_no_longer_valid", result.errorDetail());
    }

    @Test
    void export_mapsDescription_toADFFormat_andIncludesSqaiExportLabel() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        server = startServer("/rest/api/3/issue", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 201, "{\"id\":\"10002\",\"key\":\"PRJ-8\",\"self\":\"https://jira.local/rest/api/3/issue/10002\"}");
        });

        JiraAdapter adapter = new JiraAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder()
            .testAutomationId("88")
            .attributes("{\"title\":\"ADF case\",\"description\":\"ADF description\",\"expected_result\":\"Done\"}")
            .steps("[]")
            .build();

        ExportResult result = adapter.export(testCase, new Credentials("token", "qa@company.com"), baseUrl(), "PRJ", "Sprint 2", null);

        assertEquals("EXPORTED", result.status());

        JsonNode fields = new ObjectMapper().readTree(requestBody.get()).path("fields");
        assertEquals("doc", fields.path("description").path("type").asText());
        assertEquals(1, fields.path("description").path("version").asInt());
        assertEquals("ADF description",
            fields.path("description").path("content").get(0).path("content").get(0).path("text").asText());
        assertTrue(fields.path("labels").isArray());
        assertEquals("sqai-export", fields.path("labels").get(0).asText());
    }

    @Test
    void buildStepsADF_generatesTableWithThreeColumns_forThreeSteps() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        server = startServer("/rest/api/3/issue", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 201, "{\"id\":\"10003\",\"key\":\"PRJ-9\",\"self\":\"https://jira.local/rest/api/3/issue/10003\"}");
        });

        JiraAdapter adapter = new JiraAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder()
            .testAutomationId("99")
            .attributes("{\"title\":\"Steps case\"}")
            .steps("[{\"action\":\"A1\",\"expected_result\":\"R1\"},{\"action\":\"A2\",\"expected_result\":\"R2\"},{\"action\":\"A3\",\"expected_result\":\"R3\"}]")
            .build();

        adapter.export(testCase, new Credentials("token", "qa@company.com"), baseUrl(), "PRJ", "Sprint 3", null);

        JsonNode rows = new ObjectMapper().readTree(requestBody.get())
            .path("fields")
            .path("customfield_sqai_steps")
            .path("content")
            .get(0)
            .path("content");

        assertEquals(4, rows.size());
        assertEquals(3, rows.get(0).path("content").size());
        assertEquals("tableRow", rows.get(0).path("type").asText());
        assertEquals("tableHeader", rows.get(0).path("content").get(0).path("type").asText());
        assertEquals("tableRow", rows.get(3).path("type").asText());
        assertEquals(3, rows.get(3).path("content").size());
        assertEquals("tableCell", rows.get(3).path("content").get(1).path("type").asText());
        assertEquals("tableCell", rows.get(3).path("content").get(2).path("type").asText());
    }

    @Test
    void buildStepsADF_handlesEmptyStepsList() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        server = startServer("/rest/api/3/issue", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 201, "{\"id\":\"10004\",\"key\":\"PRJ-10\",\"self\":\"https://jira.local/rest/api/3/issue/10004\"}");
        });

        JiraAdapter adapter = new JiraAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder()
            .testAutomationId("111")
            .attributes("{\"title\":\"Empty steps\"}")
            .steps("[]")
            .build();

        adapter.export(testCase, new Credentials("token", "qa@company.com"), baseUrl(), "PRJ", "Sprint 4", null);

        JsonNode rows = new ObjectMapper().readTree(requestBody.get())
            .path("fields")
            .path("customfield_sqai_steps")
            .path("content")
            .get(0)
            .path("content");

        assertEquals(1, rows.size());
        assertEquals("tableRow", rows.get(0).path("type").asText());
        assertEquals(3, rows.get(0).path("content").size());
        assertEquals("tableHeader", rows.get(0).path("content").get(1).path("type").asText());
    }

    @Test
    void buildAtlassianDoc_handlesNullText() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        server = startServer("/rest/api/3/issue", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 201, "{\"id\":\"10005\",\"key\":\"PRJ-11\",\"self\":\"https://jira.local/rest/api/3/issue/10005\"}");
        });

        JiraAdapter adapter = new JiraAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder()
            .testAutomationId("112")
            .attributes("{\"title\":\"Null text case\"}")
            .steps("[]")
            .build();

        adapter.export(testCase, new Credentials("token", "qa@company.com"), baseUrl(), "PRJ", "Sprint 5", null);

        JsonNode fields = new ObjectMapper().readTree(requestBody.get()).path("fields");
        assertEquals("", fields.path("description").path("content").get(0).path("content").get(0).path("text").asText());
        assertEquals("", fields.path("customfield_sqai_expected_result").path("content").get(0).path("content").get(0).path("text").asText());
    }

    @Test
    void listDestinations_returnsActiveAndFutureSprints_forDropdown() throws Exception {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/rest/agile/1.0/board", exchange ->
            respond(exchange, 200, "{" +
                "\"values\":[{" +
                "\"id\":11,\"name\":\"Main Board\"},{\"id\":22,\"name\":\"QA Board\"}" +
                "]}")
        );
        server.createContext("/rest/agile/1.0/board/11/sprint", exchange ->
            respond(exchange, 200, "{" +
                "\"values\":[{" +
                "\"id\":101,\"name\":\"Sprint 41\",\"state\":\"active\"},{" +
                "\"id\":102,\"name\":\"Sprint 42\",\"state\":\"future\"}" +
                "]}")
        );
        server.createContext("/rest/agile/1.0/board/22/sprint", exchange ->
            respond(exchange, 200, "{" +
                "\"values\":[{" +
                "\"id\":103,\"name\":\"Sprint 42\",\"state\":\"future\"}" +
                "]}")
        );
        server.start();

        JiraAdapter adapter = new JiraAdapter(newRestTemplate(), new ObjectMapper());
        List<ProviderDestinationOption> options = adapter.listDestinations(
            baseUrl(), "PRJ", new Credentials("token", "qa@company.com"), List.of("active", "future", "closed"));

        assertEquals(2, options.size());
        assertEquals("Sprint 41", options.get(0).name());
        assertEquals("Sprint 42", options.get(1).name());
        assertEquals("Sprint 42 (future)", options.get(1).displayName());
    }

    @Test
    void export_whenSqaiCaseIdAlreadyExists_assignsNextHighestCaseId() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/rest/api/3/project/PRJ", exchange ->
            respond(exchange, 200, "{\"issueTypes\":[{\"id\":\"10003\",\"name\":\"Task\",\"subtask\":false}]}")
        );
        server.createContext("/rest/api/3/search", exchange -> {
            String query = exchange.getRequestURI().getQuery();
            if (query != null && query.contains("maxResults=1")) {
                respond(exchange, 200, "{\"total\":1,\"issues\":[{\"id\":\"20001\"}]}");
                return;
            }

            respond(exchange, 200, "{" +
                "\"issues\":[{" +
                "\"fields\":{\"customfield_sqai_case_id\":\"150\"}}]}"
            );
        });
        server.createContext("/rest/api/3/issue", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            respond(exchange, 201, "{\"id\":\"10001\",\"key\":\"PRJ-7\",\"self\":\"https://jira.local/rest/api/3/issue/10001\"}");
        });
        server.start();

        JiraAdapter adapter = new JiraAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder()
            .testAutomationId("77")
            .attributes("{\"title\":\"Collision case\",\"description\":\"Validate collision\"}")
            .steps("[]")
            .build();

        ExportResult result = adapter.export(testCase, new Credentials("token", "qa@company.com"), baseUrl(), "PRJ", "Sprint 1", null);

        assertEquals("EXPORTED", result.status());
        JsonNode root = new ObjectMapper().readTree(requestBody.get());
        assertEquals("151", root.path("fields").path("customfield_sqai_case_id").asText());
    }

    private HttpServer startServer(String path, HttpHandler handler) throws IOException {
        HttpServer localServer = HttpServer.create(new InetSocketAddress(0), 0);
        localServer.createContext(path, handler);
        localServer.start();
        return localServer;
    }

    private String baseUrl() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    private RestTemplate newRestTemplate() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(500);
        factory.setReadTimeout(500);
        return new RestTemplate(factory);
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, response.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response);
        }
    }
}
