package com.kraken.services.v1;

import com.kraken.dto.responses.v1.ConnectionTestResult;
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
import java.util.Base64;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class ConnectionValidationServiceTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void jira200_returnsSuccessAndUsesExpectedAuthorization() throws Exception {
        AtomicReference<String> authHeader = new AtomicReference<>(null);
        server = startServer("/rest/api/3/myself", exchange -> {
            authHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
            respond(exchange, 200, "{}");
        });

        ConnectionValidationService service = newService(500, 500);
        ConnectionTestResult result = service.test("jira", baseUrl(), "jira-token", "qa@company.com");

        assertTrue(result.success());
        assertEquals(ConnectionValidationService.MESSAGE_SUCCESS, result.message());

        String expectedBasic = Base64.getEncoder()
            .encodeToString("qa@company.com:jira-token".getBytes(StandardCharsets.UTF_8));
        assertEquals("Basic " + expectedBasic, authHeader.get());
    }

    @Test
    void azure200_returnsSuccessAndUsesExpectedAuthorization() throws Exception {
        AtomicReference<String> authHeader = new AtomicReference<>(null);
        server = startServer("/_apis/projects", exchange -> {
            authHeader.set(exchange.getRequestHeaders().getFirst("Authorization"));
            assertEquals("api-version=7.1", exchange.getRequestURI().getQuery());
            respond(exchange, 200, "{}");
        });

        ConnectionValidationService service = newService(500, 500);
        ConnectionTestResult result = service.test("azure_devops", baseUrl(), "pat-token", null);

        assertTrue(result.success());
        assertEquals(ConnectionValidationService.MESSAGE_SUCCESS, result.message());

        String expectedBasic = Base64.getEncoder()
            .encodeToString(":pat-token".getBytes(StandardCharsets.UTF_8));
        assertEquals("Basic " + expectedBasic, authHeader.get());
    }

    @Test
    void jira401_returnsInvalidCredentialsMessage() throws Exception {
        server = startServer("/rest/api/3/myself", exchange -> respond(exchange, 401, "{}"));

        ConnectionValidationService service = newService(500, 500);
        ConnectionTestResult result = service.test("jira", baseUrl(), "wrong", "qa@company.com");

        assertFalse(result.success());
        assertEquals(ConnectionValidationService.MESSAGE_INVALID_CREDENTIALS, result.message());
    }

    @Test
    void timeout_returnsExpectedTimeoutMessage() throws Exception {
        server = startServer("/rest/api/3/myself", exchange -> {
            try {
                Thread.sleep(1000);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
            respond(exchange, 200, "{}");
        });

        ConnectionValidationService service = newService(100, 100);
        ConnectionTestResult result = service.test("jira", baseUrl(), "token", "qa@company.com");

        assertFalse(result.success());
        assertEquals(ConnectionValidationService.MESSAGE_TIMEOUT, result.message());
    }

    @Test
    void http503_returnsServerUnavailableMessage() throws Exception {
        server = startServer("/rest/api/3/myself", exchange -> respond(exchange, 503, "{}"));

        ConnectionValidationService service = newService(500, 500);
        ConnectionTestResult result = service.test("jira", baseUrl(), "token", "qa@company.com");

        assertFalse(result.success());
        assertEquals(ConnectionValidationService.MESSAGE_SERVER_UNAVAILABLE, result.message());
    }

    private ConnectionValidationService newService(int connectTimeoutMs, int readTimeoutMs) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(connectTimeoutMs);
        factory.setReadTimeout(readTimeoutMs);
        RestTemplate template = new RestTemplate(factory);
        return new ConnectionValidationService(template);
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

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] response = body.getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, response.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(response);
        }
    }
}
