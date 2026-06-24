package com.kraken.tests;

import io.cucumber.java.en.*;
import io.cucumber.java.Scenario;
import org.junit.jupiter.api.Assertions;
import io.cucumber.java.Before;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;

/**
 * Pasos Cucumber para pruebas API REST.
 * Anotaciones en inglés (Given / When / Then / And),
 * texto de los steps en español.
 */
public class ApiSteps {

    /* -------------------------- Campos de apoyo -------------------------- */
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    private final Map<String, String> defaultHeaders = new HashMap<>();

    private String baseUrl;
    private HttpResponse<String> response;
    // nuevo: para medir tiempo de respuesta
    private long requestStartTime;
    private Scenario scenarioCtx;

    /* ------------------------------ GIVEN -------------------------------- */

    @Given("La URL base de la API es {string}")
    public void laUrlBaseEs(String url) {
        this.baseUrl = url;
        System.out.println("🌐 Base URL = " + url);
    }

    @Given("El header {string} es {string}")
    public void elHeaderEs(String nombre, String valor) {
        defaultHeaders.put(nombre, valor);
        System.out.println("🪄 Header agregado: " + nombre + "=" + valor);
    }

    @Given("La autenticación básica es usuario {string} y contraseña {string}")
    public void autenticacionBasica(String user, String pwd) {
        String token = Base64.getEncoder()
                .encodeToString((user + ":" + pwd)
                        .getBytes(StandardCharsets.UTF_8));
        defaultHeaders.put("Authorization", "Basic " + token);
        System.out.println("🔐 Auth básica configurada para " + user);
    }

    /* ------------------------------ WHEN --------------------------------- */

   @When("Realizo GET a {string}")
    public void realizoGet(String path) throws Exception {
        // Determinar la URL final (acepta absolute o relative)
        String finalUrl = determinarUrl(path);
        System.out.println("➡️ GET " + finalUrl);

        // Mostrar en log (solo consola) los headers que se enviarán
        if (!defaultHeaders.isEmpty()) {
            System.out.println("Headers a enviar:");
            defaultHeaders.forEach((k, v) -> System.out.println("   " + k + ": " + v));
        }

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(finalUrl))
                .GET();

        // Solo agregar headers si existen
        String[] headers = flattenHeaders();
        if (headers.length > 0) {
            builder.headers(headers);
        }

        HttpRequest req = builder.build();
        // capturar tiempo antes de enviar
        requestStartTime = System.currentTimeMillis();
        response = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());

        int statusCode = response.statusCode();
        System.out.println("✅ Respuesta HTTP: " + statusCode);

        // Log en consola de headers y body (NO registrar en Scenario)
        System.out.println("\n📋 HEADERS DE RESPUESTA:");
        response.headers().map().forEach((k, v) -> System.out.println("   " + k + ": " + String.join(", ", v)));

        System.out.println("\n📄 RESPONSE BODY (raw):");
        String body = response.body();
        System.out.println(body == null ? "(Cuerpo vacío)" : body);

        // Intentar formatear como JSON solo para consola
        if (body != null && !body.trim().isEmpty()) {
            try {
                ObjectMapper mapper = new ObjectMapper();
                Object json = mapper.readValue(body, Object.class);
                String prettyJson = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(json);
                System.out.println("\n📄 RESPONSE BODY (pretty JSON):");
                System.out.println(prettyJson);
            } catch (Exception ignored) {
                // no es JSON; ya mostramos el raw
            }
        }
    }

    @When("Realizo POST a {string} con cuerpo: {string}")
    public void realizoPost(String path, String body) throws Exception {
        // Determinar la URL final7
        String finalUrl = determinarUrl(path);

        // Limpiar el body JSON si viene con formato especial
        String cleanBody = limpiarJsonBody(body);
        
        System.out.println("➡️ POST " + finalUrl);
        System.out.println("📄 Body: " + cleanBody);
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(finalUrl))
                .header("Content-Type", "application/json");

        // Solo agregar headers si existen
        String[] headers = flattenHeaders();
        if (headers.length > 0) {
            builder.headers(headers);
        }

        HttpRequest req = builder.POST(HttpRequest.BodyPublishers.ofString(cleanBody)).build();
        // capturar tiempo antes de enviar
        requestStartTime = System.currentTimeMillis();
        response = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        System.out.println("✅ HTTP status = " + response.statusCode());
    }

    /**
     * Determina la URL final basándose en si es absoluta o relativa
     */
    private String determinarUrl(String path) {
        if (path.startsWith("http://") || path.startsWith("https://")) {
            return path;
        } else {
            if (baseUrl == null) {
                throw new IllegalStateException(
                        "Se requiere configurar la URL base primero usando: Given La URL base de la API es \"...\"");
            }
            return baseUrl + path;
        }
    }

    /**
     * Limpia y formatea el JSON body
     */
    private String limpiarJsonBody(String body) {
        if (body == null || body.trim().isEmpty()) {
            return body;
        }

        try {
            ObjectMapper mapper = new ObjectMapper();
            // Intentar parsear como JSON para validar estructura
            Object jsonObject = mapper.readValue(body, Object.class);
            // Serializar en formato compacto pero válido
            return mapper.writeValueAsString(jsonObject);
        } catch (Exception e) {
            // Si falla el parsing JSON, hacer limpieza básica sin dañar estructura
            System.out.println("⚠️ Body no es JSON válido, aplicando limpieza básica: " + e.getMessage());
            return body.trim()
                    .replaceAll("\\s{2,}", " ")     // Múltiples espacios -> un espacio
                    .replaceAll("\\n\\s*", "")      // Eliminar saltos de línea con espacios
                    .replaceAll("\\r", "")          // Eliminar retornos de carro
                    .replaceAll("\\t", "");         // Eliminar tabulaciones
        }
    }

    @When("Realizo PUT a {string} con cuerpo: {string}")
    public void realizoPut(String path, String body) throws Exception {
        // Determinar la URL final (acepta absolute o relative)
        String finalUrl = determinarUrl(path);

        // Limpiar/normalizar el body igual que en POST
        String cleanBody = limpiarJsonBody(body);

        // --- DEBUG: mostrar URL, headers y body tal como se enviarán ---
        System.out.println("➡️ PUT -> URL final: " + finalUrl);
        System.out.println("Headers a enviar:");
        for (Map.Entry<String, String> h : defaultHeaders.entrySet()) {
            System.out.println("   " + h.getKey() + ": " + h.getValue());
        }
        System.out.println("Content-Type: application/json");
        System.out.println("📄 Body a enviar (raw):");
        System.out.println(cleanBody);
        // ---------------------------------------------------------------

        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(finalUrl))
                .header("Content-Type", "application/json");

        // Agregar headers por defecto si existen
        String[] headers = flattenHeaders();
        if (headers.length > 0) {
            builder.headers(headers);
        }

        HttpRequest req = builder.PUT(HttpRequest.BodyPublishers.ofString(cleanBody)).build();

        // capturar tiempo antes de enviar
        requestStartTime = System.currentTimeMillis();
        response = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        System.out.println("✅ HTTP status = " + response.statusCode());
    }

    @When("Elimino el recurso {string}")
    public void eliminoRecurso(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(baseUrl + path))
                .headers(flattenHeaders())
                .DELETE()
                .build();
        // capturar tiempo antes de enviar
        requestStartTime = System.currentTimeMillis();
        response = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
    }

    /* ------------------------------ THEN --------------------------------- */

    @Then("El código HTTP debe ser {int}")
    public void codigoHttpDebeSer(int esperado) {
        int actual = response.statusCode();
        System.out.println("🔍 HTTP status = " + actual);
        Assertions.assertEquals(esperado, actual,
                "Se esperaba HTTP " + esperado + " pero fue " + actual);
    }

    @And("La respuesta debe contener {string}")
    public void respuestaDebeContener(String texto) {
        Assertions.assertTrue(response.body().contains(texto),
                "El body no contiene el texto esperado: " + texto);
    }

    @Then("El header de respuesta {string} debe ser {string}")
    public void headerRespuestaDebeSer(String nombre, String valorEsperado) {
        String actual = response.headers().firstValue(nombre).orElse("");
        Assertions.assertEquals(valorEsperado, actual,
                "Header " + nombre + " inesperado: " + actual);
    }

    @Then("El campo JSON {string} debe ser {string}")
    public void campoJsonDebeSer(String jsonPointer, String valorEsperado) throws Exception {
        JsonNode root = new ObjectMapper().readTree(response.body());
        JsonNode nodo = root.at(jsonPointer.startsWith("/") ? jsonPointer : "/" + jsonPointer);
        Assertions.assertFalse(nodo.isMissingNode(),
                "El campo JSON '" + jsonPointer + "' no existe");
        Assertions.assertEquals(valorEsperado, nodo.asText(),
                "Valor inesperado para '" + jsonPointer + "'");
    }

    @Then("La respuesta JSON debe contener la clave {string}")
    public void respuestaJsonDebeContenerClave(String clave) throws Exception {
        JsonNode root = new ObjectMapper().readTree(response.body());
        Assertions.assertTrue(root.has(clave),
                "La respuesta JSON no contiene la clave '" + clave + "'");
    }

    @Then("La longitud del body debe ser mayor a {int} bytes")
    public void longitudBodyMayorA(int minBytes) {
        int len = response.body().getBytes(StandardCharsets.UTF_8).length;
        Assertions.assertTrue(len > minBytes,
                "Se esperaba body > " + minBytes + " bytes, fue " + len);
    }

    /*
     * ------------------------------ THEN - visualización response
     * ------------------------------
     */

    @Before
    public void setScenario(Scenario scenario) {
        this.scenarioCtx = scenario;
    }

    @Then("Muestro solo el body del response")
    public void muestroBodyResponse() {
        Scenario scenario = this.scenarioCtx;

        if (response == null) {
            String msg = "❌ No hay response disponible.";
            System.out.println(msg);
            if (scenario != null)
                scenario.log(msg);
            return;
        }

        long responseTime = System.currentTimeMillis() - requestStartTime;
        int statusCode = response.statusCode();
        String statusIcon = getStatusIcon(statusCode);
        String statusMessage = getStatusMessage(statusCode);

        // Mostrar estado y tiempo
        String headerLine = String.format("🔍 STATUS: %s %d - %s    ⏱ %d ms", statusIcon, statusCode, statusMessage,
                responseTime);
        System.out.println(headerLine);
        if (scenario != null)
            scenario.log(headerLine);
        System.out.println("\n📄 RESPONSE BODY (raw):");
        String body = response.body();
        System.out.println(body);
        if (scenario != null) {
            try {
                scenario.attach(body.getBytes(StandardCharsets.UTF_8), "text/plain", "response_raw.txt");
            } catch (Exception attachEx) {
                String warn = "⚠️ No se pudo adjuntar el body raw: " + attachEx.getMessage();
                System.out.println(warn);
                scenario.log(warn);
            }
        }
        // Intentar formatear como JSON y, si es válido, mostrar y adjuntar la versión
        try {
            ObjectMapper mapper = new ObjectMapper();
            Object json = mapper.readValue(body, Object.class);
            String prettyJson = mapper.writerWithDefaultPrettyPrinter().writeValueAsString(json);

            System.out.println("\n📄 RESPONSE BODY (pretty JSON):");
            System.out.println(prettyJson);
            if (scenario != null) {
                try {
                    scenario.attach(prettyJson.getBytes(StandardCharsets.UTF_8), "application/json", "response.json");
                } catch (Exception attachEx) {
                    String warn = "⚠️ No se pudo adjuntar el body JSON formateado: " + attachEx.getMessage();
                    System.out.println(warn);
                    scenario.log(warn);
                }
            }
        } catch (Exception e) {
            String info = "\nℹ️ El body no es JSON válido, mostrado como texto plano.";
            System.out.println(info);
            if (scenario != null)
                scenario.log(info);
        }

        // Mensaje visible si hay error o status inesperado (por ejemplo 418)
        if (statusCode >= 400 || statusCode == 418) {
            String err = String.format("❌ Response indica error o estado inesperado: %d - %s", statusCode,
                    statusMessage);
            System.out.println(err);
            if (scenario != null)
                scenario.log(err);
            // if (statusCode == 418) {
            //     String hint = "🔎 Sugerencia: verifica la URL/endpoint. Restful-Booker usa '/booking' en minúsculas.";
            //     System.out.println(hint);
            //     if (scenario != null)
            //         scenario.log(hint);
            // }
        }
    }

    /*
     * --------------------------- MÉTODOS AUXILIARES PARA RESPONSE
     * --------------------------------
     */

    /**
     * Obtiene el icono apropiado según el status code
     */
    private String getStatusIcon(int statusCode) {
        if (statusCode >= 200 && statusCode < 300)
            return "✅";
        if (statusCode >= 300 && statusCode < 400)
            return "🔄";
        if (statusCode >= 400 && statusCode < 500)
            return "⚠️";
        if (statusCode >= 500)
            return "❌";
        return "ℹ️";
    }

    /**
     * Obtiene el mensaje descriptivo del status code
     */
    private String getStatusMessage(int statusCode) {
        return switch (statusCode) {
            case 200 -> "OK";
            case 201 -> "Created";
            case 202 -> "Accepted";
            case 204 -> "No Content";
            case 300 -> "Multiple Choices";
            case 301 -> "Moved Permanently";
            case 302 -> "Found";
            case 304 -> "Not Modified";
            case 400 -> "Bad Request";
            case 401 -> "Unauthorized";
            case 403 -> "Forbidden";
            case 404 -> "Not Found";
            case 405 -> "Method Not Allowed";
            case 409 -> "Conflict";
            case 422 -> "Unprocessable Entity";
            case 429 -> "Too Many Requests";
            case 500 -> "Internal Server Error";
            case 502 -> "Bad Gateway";
            case 503 -> "Service Unavailable";
            case 504 -> "Gateway Timeout";
            default -> "Unknown Status";
        };
    }
    /* --------------------------- UTILIDAD -------------------------------- */

    /**
     * Convierte defaultHeaders en arreglo plano "k1,v1,k2,v2…" para HttpRequest.
     */
    private String[] flattenHeaders() {
        return defaultHeaders.entrySet().stream()
                .flatMap(e -> java.util.stream.Stream.of(e.getKey(), e.getValue()))
                .toArray(String[]::new);
    }
}
