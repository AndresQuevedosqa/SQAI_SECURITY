package com.kraken.services.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.models.TestCase;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AzureDevOpsAdapterTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void export_buildsXmlStepsAndReturnsExported() throws Exception {
        AtomicReference<String> createBody = new AtomicReference<>();
        AtomicReference<String> contentType = new AtomicReference<>();
        AtomicReference<String> patchBody = new AtomicReference<>();

        server = startServer("/MyProject/_apis/wit/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            String method = exchange.getRequestMethod();
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);

            if (path.contains("classificationnodes")) {
                // Iteration tree query
                respond(exchange, 200, "{\"name\":\"MyProject\",\"path\":\"\\\\MyProject\\\\Iteration\",\"children\":[{\"name\":\"Release\",\"path\":\"\\\\MyProject\\\\Iteration\\\\Release\",\"children\":[{\"name\":\"Iteration\",\"path\":\"\\\\MyProject\\\\Iteration\\\\Release\\\\Iteration\"}]}]}");
            } else if ("POST".equals(method)) {
                createBody.set(body);
                contentType.set(exchange.getRequestHeaders().getFirst("Content-type"));
                respond(exchange, 201, "{\"id\":\"901\",\"url\":\"https://dev.azure.com/org/MyProject/_workitems/edit/901\"}");
            } else if ("PATCH".equals(method)) {
                patchBody.set(body);
                respond(exchange, 200, "{\"id\":\"901\"}");
            } else {
                respond(exchange, 404, "{}");
            }
        });

        AzureDevOpsAdapter adapter = new AzureDevOpsAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder()
            .testAutomationId("88")
            .attributes("{\"title\":\"Case XML\",\"description\":\"Description XML\"}")
            .steps("[{\"action\":\"Step <1>\",\"expected_result\":\"Result & one\"}]")
            .build();

        ExportResult result = adapter.export(testCase, new Credentials("pat", null), baseUrl(), "MyProject", "Iteration", null);

        assertEquals("EXPORTED", result.status());
        assertEquals("901", result.externalId());

        // Verify the create payload does NOT contain IterationPath
        JsonNode patch = new ObjectMapper().readTree(createBody.get());
        assertEquals("Case XML", patch.get(0).path("value").asText());
        assertEquals("Description XML", patch.get(1).path("value").asText());
        assertFalse(createBody.get().contains("System.IterationPath"));
        assertEquals("application/json-patch+json", contentType.get());

        // Verify that IterationPath was assigned via second PATCH
        assertNotNull(patchBody.get(), "PATCH for iteration assignment was not sent");
        assertTrue(patchBody.get().contains("System.IterationPath"));
    }

    @Test
    void export_http400OnCreate_returnsError() throws Exception {
        server = startServer("/MyProject/_apis/wit/", exchange -> {
            String path = exchange.getRequestURI().getPath();
            if (path.contains("classificationnodes")) {
                respond(exchange, 200, "{\"name\":\"MyProject\",\"children\":[]}");
            } else {
                respond(exchange, 400, "{\"message\":\"TF401347: Iteration path not found\"}");
            }
        });

        AzureDevOpsAdapter adapter = new AzureDevOpsAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder().testAutomationId("3").attributes("{}").steps("[]").build();

        ExportResult result = adapter.export(testCase, new Credentials("pat", null), baseUrl(), "MyProject", "Bad/Path", null);

        assertEquals("EXPORT_ERROR", result.status());
        assertTrue(result.errorDetail().contains("destination_no_longer_valid"));
    }

    @Test
    void escapeXml_escapesAllReservedChars() {
        AzureDevOpsAdapter adapter = new AzureDevOpsAdapter(newRestTemplate(), new ObjectMapper());
        String escaped = adapter.escapeXml("<tag> & \"quote\" 'apos'");

        assertEquals("&lt;tag&gt; &amp; &quot;quote&quot; &apos;apos&apos;", escaped);
    }

    @Test
    void export_emptySteps_createsWorkItemSuccessfully() throws Exception {
        AtomicReference<String> requestBody = new AtomicReference<>();
        server = startServer("/MyProject/_apis/wit/", exchange -> {
            String method = exchange.getRequestMethod();
            String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            if ("POST".equals(method)) {
                requestBody.set(body);
                respond(exchange, 201, "{\"id\":\"902\",\"url\":\"https://dev.azure.com/org/MyProject/_workitems/edit/902\"}");
            } else {
                respond(exchange, 200, "{}");
            }
        });

        AzureDevOpsAdapter adapter = new AzureDevOpsAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder()
            .testAutomationId("89")
            .attributes("{\"title\":\"Empty XML\"}")
            .steps("[]")
            .build();

        ExportResult result = adapter.export(testCase, new Credentials("pat", null), baseUrl(), "MyProject", "", null);

        assertEquals("EXPORTED", result.status());
        // Empty steps XML should NOT be sent
        assertFalse(requestBody.get().contains("Microsoft.VSTS.TCM.Steps"));
    }

    @Test
    void export_customFieldRejected_retriesWithoutIt() throws Exception {
        AtomicReference<Integer> callCount = new AtomicReference<>(0);
        server = startServer("/MyProject/_apis/wit/", exchange -> {
            String method = exchange.getRequestMethod();
            if (!"POST".equals(method)) {
                respond(exchange, 200, "{}");
                return;
            }
            int count = callCount.updateAndGet(c -> c + 1);
            if (count == 1) {
                respond(exchange, 400, "{\"message\":\"Field 'Custom.SQAiCaseId' does not exist\"}");
            } else {
                respond(exchange, 201, "{\"id\":\"903\"}");
            }
        });

        AzureDevOpsAdapter adapter = new AzureDevOpsAdapter(newRestTemplate(), new ObjectMapper());
        TestCase testCase = TestCase.builder()
            .testAutomationId("90")
            .attributes("{\"title\":\"Retry test\"}")
            .steps("[]")
            .build();

        ExportResult result = adapter.export(testCase, new Credentials("pat", null), baseUrl(), "MyProject", "", null);

        assertEquals("EXPORTED", result.status());
        assertEquals(2, callCount.get());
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
        HttpComponentsClientHttpRequestFactory factory = new HttpComponentsClientHttpRequestFactory();
        factory.setConnectTimeout(500);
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
