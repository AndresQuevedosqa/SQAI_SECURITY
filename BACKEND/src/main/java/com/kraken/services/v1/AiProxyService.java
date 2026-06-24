package com.kraken.services.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.responses.v1.ApiResponseDTO;
import com.kraken.models.User;
import com.kraken.repositories.LibraryApplicationRepository;
import com.kraken.utilities.SecurityUtils;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import com.kraken.repositories.LibraryApplicationRepository;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AiProxyService {

    private static final org.slf4j.Logger logger = org.slf4j.LoggerFactory.getLogger(AiProxyService.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;
    private final SecurityUtils securityUtils;
    private final com.kraken.repositories.TestCaseRequestRepository testCaseRequestRepository;
    private final com.kraken.repositories.AiIntegrationRepository aiIntegrationRepository;
    private final LibraryApplicationRepository libraryApplicationRepository;

    @Value("${AI_BACKEND_ENDPOINT}")
    private String aiBackendEndpoint;

    @Value("${AI_BACKEND_API_KEY}")
    private String aiBackendApiKey;

    @Value("${AI_BACKEND_API_KEY_HEADER_NAME:X-API-KEY}")
    private String apiKeyHeaderName;

    public ResponseEntity<JsonNode> forward(JsonNode payload) {
        //Extraer el prompt
        // String prompt = getString(payload, "prompt");

        // //Validar si está en la base de datos
        // if(StringUtils.hasText(prompt) && testCaseRequestRepository.findByPrompt(prompt).isPresent()){
        //     ApiResponseDTO<Void> response = new ApiResponseDTO<>(
        //             false,
        //             HttpStatus.CONFLICT.value(),
        //             "Error al crear el prompt, ya existe",
        //             List.of(new ApiResponseDTO.ApiError("Prompt already exists", "prompt")),
        //             null
        //     );

        //     //Devuelve la respuesta con la estructura
        //     return ResponseEntity.status(HttpStatus.CONFLICT).body(objectMapper.valueToTree(response));
        // }
        return forward(payload, null);
    }

    /**
     * F8 — Variante para modo async. Llama al upstream (n8n) y retorna la
     * respuesta SIN persistir un TestCaseRequest nuevo. La persistencia (y
     * actualización de status) la maneja {@link AiJobService} sobre el record
     * existente creado al submit.
     *
     * <p>Esto evita doble persistencia (record en PENDING+RUNNING+COMPLETED por
     * AiJobService + record extra por AiProxyService) y elimina log noise del
     * "Failed to persist TestCaseRequest" que ocurriría porque el @Async task
     * no tiene SecurityContext propio.
     *
     * @param payload payload a enviar al upstream n8n
     * @return respuesta del upstream tal cual (status + body + headers)
     * @since F8 (2026-06)
     */
    public ResponseEntity<JsonNode> forwardForAsyncJob(JsonNode payload) {
        return forward(payload, null, false);
    }

    public ResponseEntity<JsonNode> forward(JsonNode payload, Map<String, String> queryParams) {
        return forward(payload, queryParams, true);
    }

    /**
     * Variante interna con flag {@code persistRequest}. Cuando es {@code false}
     * (modo async F8) se omite el bloque que crea un TestCaseRequest nuevo;
     * todo lo demás (parsing, error detection, headers) se mantiene idéntico.
     *
     * @param persistRequest si {@code true} (default legacy), crea TestCaseRequest
     *                       al recibir respuesta 2xx; si {@code false} (F8), no
     *                       persiste nada y delega esa responsabilidad al caller
     */
    public ResponseEntity<JsonNode> forward(JsonNode payload, Map<String, String> queryParams, boolean persistRequest) {
        // Log configuration values when consuming the proxy endpoint (API key masked for safety)
        logger.info("AI Proxy config: endpoint={}, apiKeyHeaderName={}, apiKeyMasked={}",
                aiBackendEndpoint,
                apiKeyHeaderName,
                mask(aiBackendApiKey));

        if (aiBackendEndpoint == null || aiBackendEndpoint.isBlank()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(objectMapper.createObjectNode()
                            .put("error", "AI backend endpoint not configured (AI_BACKEND_ENDPOINT)"));
        }
        if (aiBackendApiKey == null || aiBackendApiKey.isBlank()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(objectMapper.createObjectNode()
                            .put("error", "AI backend API key not configured (AI_BACKEND_API_KEY)"));
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
        // Send both common auth styles to maximize compatibility with n8n setups
        headers.set(apiKeyHeaderName, aiBackendApiKey);
        headers.setBearerAuth(aiBackendApiKey);

        HttpEntity<JsonNode> requestEntity = new HttpEntity<>(payload, headers);

        // Build URL with query parameters if provided
        String targetUrl = buildUrlWithQueryParams(aiBackendEndpoint, queryParams, null);
        logger.info("Sending request to: {}", targetUrl);

        try {
            ResponseEntity<String> response = restTemplate.exchange(
                    targetUrl,
                    HttpMethod.POST,
                    requestEntity,
                    String.class
            );

             JsonNode body = null;
            try {
                body = (response.getBody() == null || response.getBody().isBlank())
                        ? objectMapper.createObjectNode()
                        : objectMapper.readTree(response.getBody());
            } catch (Exception parseEx) {
                // If the response isn't JSON, wrap it as text
                body = objectMapper.createObjectNode().put("data", response.getBody());
            }

            // Check for error status codes in the response body (nested in array or direct)
            HttpStatus finalStatusCode = HttpStatus.resolve(response.getStatusCode().value());
            
            // Handle array response structure
            if (body.isArray() && body.size() > 0) {
                JsonNode firstElement = body.get(0);
                if (firstElement.has("output")) {
                    JsonNode output = firstElement.get("output");
                    if (output.has("status_code")) {
                        int statusCode = output.get("status_code").asInt();
                        if (statusCode >= 400) {
                            finalStatusCode = HttpStatus.valueOf(statusCode);
                        }
                    }
                }
            }
            // Handle direct object response structure  
            else if (body.isObject()) {
                if (body.has("output")) {
                    JsonNode output = body.get("output");
                    if (output.has("status_code")) {
                        int statusCode = output.get("status_code").asInt();
                        if (statusCode >= 400) {
                            finalStatusCode = HttpStatus.valueOf(statusCode);
                        }
                    }
                } else if (body.has("status_code")) {
                    int statusCode = body.get("status_code").asInt();
                    if (statusCode >= 400) {
                        finalStatusCode = HttpStatus.valueOf(statusCode);
                    }
                }
            }

            // Build headers to passthrough upstream headers (and later enrich with request id)
            HttpHeaders passthroughHeaders = new HttpHeaders();
            passthroughHeaders.putAll(response.getHeaders());
            // Avoid forwarding hop-by-hop headers such as Transfer-Encoding; the server will manage them.
            passthroughHeaders.remove(HttpHeaders.TRANSFER_ENCODING);

            // F8: si persistRequest=false (modo async), se delega la persistencia
            // al AiJobService que ya creó un registro al submit. Solo persistimos
            // un TestCaseRequest nuevo si estamos en modo legacy síncrono.
            if (persistRequest && finalStatusCode.is2xxSuccessful()) {
                // Build and persist TestCaseRequest based on payload + AI response output
                try {
                    String requestId = java.util.UUID.randomUUID().toString();

                    // Determine output node - handle new nested structure
                    JsonNode outputNode = body;
                    if (body.isArray() && body.size() > 0) {
                        // Response is an array, get first element
                        JsonNode firstElement = body.get(0);
                        if (firstElement.has("output")) {
                            outputNode = firstElement.get("output");
                        }
                    } else if (body.has("output")) {
                        outputNode = body.get("output");
                    }

                    int testCasesCount = 0;
                    // Soportar estructura agrupada: test_cases puede ser objeto con arrays por tipo
                    JsonNode tcArr = null;
                    if (outputNode.has("test_cases_output")) {
                        JsonNode testCasesOutput = outputNode.get("test_cases_output");
                        tcArr = testCasesOutput.get("test_cases");
                    } else {
                        // Fallback a estructura antigua
                        tcArr = outputNode.get("test_cases");
                    }

                    if (tcArr != null) {
                        if (tcArr.isArray()) {
                            // Estructura antigua: array directo
                            testCasesCount = tcArr.size();
                        } else if (tcArr.isObject()) {
                            // Estructura nueva: objeto con arrays por tipo (basic, alternative, etc)
                            for (JsonNode arr : tcArr) {
                                if (arr.isArray()) {
                                    testCasesCount += arr.size();
                                }
                            }
                        }
                    }

                    String prompt = getString(payload, "prompt");
                    String inputUser = getString(payload, "user_input", "userInput");
                    String fileText = getString(payload, "file_text", "fileText");
                    String modelUsed = getString(payload, "model");
                    if (modelUsed == null) {
                        modelUsed = aiIntegrationRepository.findAll().stream()
                                .findFirst().map(ai -> ai.getModel()).orElse("");
                    }
                    String provider = aiIntegrationRepository.findAll().stream()
                            .findFirst().map(ai -> ai.getAiProvider().getName()).orElse("");

                    // Resolve createdBy from authenticated user email
                    User currentUser = securityUtils.getCurrentAuthenticatedUser();
                    String createdBy = currentUser.getId();

                        if (createdBy != null) {
                        // Obtener todas las aplicaciones de la organización del usuario actual
                        String applicationId = currentUser.getProfile().getApplication().getId();
                        String organizationId = libraryApplicationRepository.findOrganizationIdByLibraryApplicationId(applicationId)
                            .orElseThrow(() -> new com.kraken.exceptions.ResourceNotFoundException("Organization not found for the given application"));
                        List<String> libraryApplicationIds = libraryApplicationRepository
                        .findLibraryApplicationIdsByOrganizationId(organizationId);

                        // Guardar el TestCaseRequest con la aplicación actual del usuario
                        com.kraken.models.TestCaseRequest entity = com.kraken.models.TestCaseRequest.builder()
                            .requestId(requestId)
                            .prompt(prompt)
                            .inputUser(inputUser)
                            .fileText(fileText)
                            .output(outputNode.toString())
                            .error(null)
                            .modelUsed(modelUsed == null ? "" : modelUsed)
                            .provider(provider == null ? "" : provider)
                            .promptTokens(0)
                            .completionTokens(0)
                            .totalTokens(0)
                            .testCasesCount(testCasesCount)
                            .acceptedTestCases(0)
                            .modifiedTestCases(0)
                            .discardedTestCases(0)
                            .createdBy(createdBy)
                            .libraryApplicationId(applicationId)
                            .build();
                        // Inject request_id into response BEFORE save — always present regardless of DB outcome
                        if (outputNode.isObject()) {
                            ((com.fasterxml.jackson.databind.node.ObjectNode) outputNode).put("request_id", requestId);
                        }
                        if (body.isObject()) {
                            ((com.fasterxml.jackson.databind.node.ObjectNode) body).put("request_id", requestId);
                        } else if (body.isArray() && body.size() > 0 && body.get(0).isObject()) {
                            ((com.fasterxml.jackson.databind.node.ObjectNode) body.get(0)).put("request_id", requestId);
                        }
                        passthroughHeaders.add("X-Request-Id", requestId);
                        try {
                            testCaseRequestRepository.save(entity);
                        } catch (Exception dbEx) {
                            logger.error("Failed to save TestCaseRequest to DB: {}", dbEx.getMessage(), dbEx);
                        }
                    } else {
                        logger.warn("Could not resolve createdBy from security context; TestCaseRequest not persisted");
                    }
                } catch (Exception saveEx) {
                    logger.error("Failed to persist TestCaseRequest: {}", saveEx.getMessage(), saveEx);
                }
            }

            // Note: passthroughHeaders may include X-Request-Id if persistence succeeded
            return ResponseEntity.status(response.getStatusCode()).headers(passthroughHeaders).body(body);
        } catch (HttpStatusCodeException ex) {
            JsonNode errorBody;
            try {
                errorBody = (ex.getResponseBodyAsString() == null || ex.getResponseBodyAsString().isBlank())
                        ? objectMapper.createObjectNode()
                        : objectMapper.readTree(ex.getResponseBodyAsString());
            } catch (Exception parseEx) {
                errorBody = objectMapper.createObjectNode()
                        .put("error", "Upstream error")
                        .put("details", ex.getResponseBodyAsString());
            }
            return ResponseEntity.status(ex.getStatusCode()).body(errorBody);
        } catch (org.springframework.web.client.ResourceAccessException tex) {
            Throwable cause = tex.getCause();
            String message = tex.getMessage();
            boolean timeout = (cause instanceof java.net.SocketTimeoutException)
                    || (message != null && message.toLowerCase().contains("timed out"));
            if (timeout) {
                return ResponseEntity.status(HttpStatus.REQUEST_TIMEOUT)
                        .body(objectMapper.createObjectNode()
                                .put("error", "AI backend timeout")
                                .put("details", tex.getMessage()));
            }
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(objectMapper.createObjectNode()
                            .put("error", "Failed to contact AI backend")
                            .put("details", tex.getMessage()));
        } catch (Exception ex) {
            logger.error("Error calling n8n webhook: {}", ex.getMessage(), ex);
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(objectMapper.createObjectNode()
                            .put("error", "Failed to contact AI backend")
                            .put("details", ex.getMessage()));
        }
    }

    public ResponseEntity<JsonNode> forwardMultipart(JsonNode payload, Map<String, String> formFields, MultipartFile file) {
        byte[] fileBytes;
        try {
            fileBytes = file.getBytes();
        } catch (Exception ex) {
            logger.error("Error reading multipart file bytes: {}", ex.getMessage(), ex);
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(objectMapper.createObjectNode()
                            .put("error", "Failed to contact AI backend")
                            .put("details", "Could not read uploaded file: " + ex.getMessage()));
        }
        String filename = (file.getOriginalFilename() == null) ? "file" : file.getOriginalFilename();
        String contentType = file.getContentType();
        return doForwardMultipart(payload, formFields, fileBytes, filename, contentType, true);
    }

    /**
     * F8.6 — Variante async del multipart. Recibe el archivo ya leído a {@code byte[]}
     * (el {@link MultipartFile} es request-scoped y no sobrevive al thread del
     * {@code @Async} job, por eso el controller lee los bytes antes de encolar) y
     * NO persiste un {@code TestCaseRequest} nuevo: la persistencia del resultado la
     * hace {@link AiJobService} sobre el record creado al submit. Simétrico a
     * {@link #forwardForAsyncJob(JsonNode)} del flujo JSON.
     *
     * @since F8.6 (2026-06)
     */
    public ResponseEntity<JsonNode> forwardMultipartForAsyncJob(JsonNode payload, Map<String, String> formFields,
            byte[] fileBytes, String filename, String contentType) {
        return doForwardMultipart(payload, formFields, fileBytes,
                filename == null ? "file" : filename, contentType, false);
    }

    /**
     * Núcleo compartido del forward multipart. {@code persistRequest=true} (modo
     * legacy síncrono) crea un {@code TestCaseRequest} nuevo e inyecta un
     * {@code request_id} random en la respuesta; {@code false} (modo async F8.6)
     * devuelve el body crudo del upstream sin persistir — eso lo hace el caller.
     */
    private ResponseEntity<JsonNode> doForwardMultipart(JsonNode payload, Map<String, String> formFields,
            byte[] fileBytes, String filename, String contentType, boolean persistRequest) {
        logger.info("AI Proxy multipart config: endpoint={}, apiKeyHeaderName={}, apiKeyMasked={}",
                aiBackendEndpoint,
                apiKeyHeaderName,
                mask(aiBackendApiKey));

        if (aiBackendEndpoint == null || aiBackendEndpoint.isBlank()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(objectMapper.createObjectNode()
                            .put("error", "AI backend endpoint not configured (AI_BACKEND_ENDPOINT)"));
        }
        if (aiBackendApiKey == null || aiBackendApiKey.isBlank()) {
            return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                    .body(objectMapper.createObjectNode()
                            .put("error", "AI backend API key not configured (AI_BACKEND_API_KEY)"));
        }

        try {
            // Build multipart body with ONLY the file (text fields go as query params)
            MultiValueMap<String, Object> multipartBody = new LinkedMultiValueMap<>();

            // File bytes + filename + contentType llegan ya leídos por parámetro: así
            // este método funciona tanto en el request thread (modo síncrono) como en
            // el thread del job async F8.6, donde el request original ya no existe.
            MediaType fileType;
            try {
                fileType = StringUtils.hasText(contentType) ? MediaType.parseMediaType(contentType) : MediaType.APPLICATION_OCTET_STREAM;
            } catch (Exception ignore) {
                fileType = MediaType.APPLICATION_OCTET_STREAM;
            }

            ByteArrayResource fileResource = new ByteArrayResource(fileBytes) {
                @Override
                public String getFilename() {
                    return filename;
                }
            };

            HttpHeaders fileHeaders = new HttpHeaders();
            fileHeaders.setContentType(fileType);
            fileHeaders.setContentDisposition(ContentDisposition.formData().name("file").filename(filename).build());
            HttpEntity<Resource> filePart = new HttpEntity<>(fileResource, fileHeaders);
            multipartBody.add("file", filePart);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.MULTIPART_FORM_DATA);
            headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
            headers.set(apiKeyHeaderName, aiBackendApiKey);
            headers.setBearerAuth(aiBackendApiKey);

            HttpEntity<MultiValueMap<String, Object>> requestEntity = new HttpEntity<>(multipartBody, headers);

            // Build URL with query parameters for text fields (n8n can read them from query params)
            String targetUrl = buildUrlWithQueryParams(aiBackendEndpoint, formFields, payload);
            logger.info("Sending multipart request to: {}", targetUrl);

            ResponseEntity<String> response = restTemplate.exchange(
                    targetUrl,
                    HttpMethod.POST,
                    requestEntity,
                    String.class
            );

            JsonNode bodyJson = null;
            try {
                bodyJson = (response.getBody() == null || response.getBody().isBlank())
                        ? objectMapper.createObjectNode()
                        : objectMapper.readTree(response.getBody());
            } catch (Exception parseEx) {
                bodyJson = objectMapper.createObjectNode().put("data", response.getBody());
            }

            HttpHeaders passthroughHeaders = new HttpHeaders();
            passthroughHeaders.putAll(response.getHeaders());
            passthroughHeaders.remove(HttpHeaders.TRANSFER_ENCODING);

            // F8.6: en modo async (persistRequest=false) NO persistimos un
            // TestCaseRequest nuevo ni inyectamos un request_id random — eso lo hace
            // AiJobService sobre el record del job, y buildStatusBody inyecta el
            // requestId del job en el output. Simétrico al flujo JSON.
            if (persistRequest) {
            // Persist TestCaseRequest similar to JSON flow
            try {
                String requestId = java.util.UUID.randomUUID().toString();

                JsonNode outputNode = bodyJson;
                if (bodyJson.has("output")) {
                    outputNode = bodyJson.get("output");
                } else if (bodyJson.isArray() && bodyJson.size() > 0 && bodyJson.get(0).has("output")) {
                    outputNode = bodyJson.get(0).get("output");
                }

                // Always inject request_id first — independent of DB save outcome
                if (outputNode.isObject()) {
                    ((com.fasterxml.jackson.databind.node.ObjectNode) outputNode).put("request_id", requestId);
                }
                if (bodyJson.isObject()) {
                    ((com.fasterxml.jackson.databind.node.ObjectNode) bodyJson).put("request_id", requestId);
                } else if (bodyJson.isArray() && bodyJson.size() > 0 && bodyJson.get(0).isObject()) {
                    ((com.fasterxml.jackson.databind.node.ObjectNode) bodyJson.get(0)).put("request_id", requestId);
                }
                passthroughHeaders.add("X-Request-Id", requestId);

                // Persist to DB (best-effort — does not affect response)
                try {
                    int testCasesCount = 0;
                    JsonNode tcArr = null;
                    if (outputNode.has("test_cases_output")) {
                        JsonNode testCasesOutput = outputNode.get("test_cases_output");
                        tcArr = testCasesOutput.get("test_cases");
                    } else {
                        tcArr = outputNode.get("test_cases");
                    }
                    if (tcArr != null) {
                        if (tcArr.isArray()) {
                            testCasesCount = tcArr.size();
                        } else if (tcArr.isObject()) {
                            for (JsonNode arr : tcArr) {
                                if (arr.isArray()) testCasesCount += arr.size();
                            }
                        }
                    }

                    String prompt = getString(payload, "prompt");
                    String inputUser = getString(payload, "user_input", "userInput");
                    String fileText = getString(payload, "file_text", "fileText");
                    String modelUsed = getString(payload, "model");
                    String provider = "";
                    if (modelUsed == null) {
                        com.kraken.models.AiIntegration aiIntegration = aiIntegrationRepository.findAll().stream().findFirst().orElse(null);
                        if (aiIntegration != null) {
                            modelUsed = aiIntegration.getModel();
                            provider = aiIntegration.getAiProvider() != null ? aiIntegration.getAiProvider().getName() : "";
                        } else {
                            modelUsed = "";
                        }
                    } else {
                        provider = aiIntegrationRepository.findAll().stream()
                                .findFirst().map(ai -> ai.getAiProvider() != null ? ai.getAiProvider().getName() : "").orElse("");
                    }

                    User currentUser = securityUtils.getCurrentAuthenticatedUser();
                    String createdBy = (currentUser != null) ? currentUser.getId() : null;
                    logger.info("[multipart] Persist attempt: createdBy={}", createdBy);

                    if (createdBy == null) {
                        logger.warn("[multipart] createdBy is null; TestCaseRequest not persisted");
                    } else {
                        String applicationId = null;
                        try {
                            if (currentUser.getProfile() != null && currentUser.getProfile().getApplication() != null) {
                                applicationId = currentUser.getProfile().getApplication().getId();
                            }
                        } catch (Exception profileEx) {
                            logger.warn("[multipart] Could not resolve applicationId: {}", profileEx.getMessage());
                        }
                        if (applicationId == null) {
                            logger.warn("[multipart] applicationId is null; saving without applicationId");
                        }

                        // Capture output snapshot BEFORE request_id injection into outputNode
                        String outputSnapshot = outputNode.toString();

                        com.kraken.models.TestCaseRequest entity = com.kraken.models.TestCaseRequest.builder()
                                .requestId(requestId)
                                .prompt(prompt)
                                .inputUser(inputUser)
                                .fileText(fileText)
                                .output(outputSnapshot)
                                .error(null)
                                .modelUsed(modelUsed == null ? "" : modelUsed)
                                .provider(provider == null ? "" : provider)
                                .promptTokens(0)
                                .completionTokens(0)
                                .totalTokens(0)
                                .testCasesCount(testCasesCount)
                                .acceptedTestCases(0)
                                .modifiedTestCases(0)
                                .discardedTestCases(0)
                                .libraryApplicationId(applicationId)
                                .createdBy(createdBy)
                                .build();
                        logger.info("[multipart] Calling save(): requestId={}, applicationId={}, testCasesCount={}", requestId, applicationId, testCasesCount);
                        testCaseRequestRepository.save(entity);
                        logger.info("[multipart] TestCaseRequest saved successfully: requestId={}", requestId);
                    }
                } catch (Exception dbEx) {
                    logger.error("[multipart] Failed to persist TestCaseRequest — {}: {}", dbEx.getClass().getName(), dbEx.getMessage(), dbEx);
                }
            } catch (Exception ex) {
                logger.error("[multipart] Failed to process response enrichment: {} — {}", ex.getClass().getSimpleName(), ex.getMessage(), ex);
            }
            } // end if (persistRequest)

            return ResponseEntity.status(response.getStatusCode()).headers(passthroughHeaders).body(bodyJson);
        } catch (HttpStatusCodeException ex) {
            JsonNode errorBody;
            try {
                errorBody = (ex.getResponseBodyAsString() == null || ex.getResponseBodyAsString().isBlank())
                        ? objectMapper.createObjectNode()
                        : objectMapper.readTree(ex.getResponseBodyAsString());
            } catch (Exception parseEx) {
                errorBody = objectMapper.createObjectNode()
                        .put("error", "Upstream error")
                        .put("details", ex.getResponseBodyAsString());
            }
            return ResponseEntity.status(ex.getStatusCode()).body(errorBody);
        } catch (org.springframework.web.client.ResourceAccessException tex) {
            Throwable cause = tex.getCause();
            String message = tex.getMessage();
            boolean timeout = (cause instanceof java.net.SocketTimeoutException)
                    || (message != null && message.toLowerCase().contains("timed out"));
            if (timeout) {
                return ResponseEntity.status(HttpStatus.REQUEST_TIMEOUT)
                        .body(objectMapper.createObjectNode()
                                .put("error", "AI backend timeout")
                                .put("details", tex.getMessage()));
            }
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(objectMapper.createObjectNode()
                            .put("error", "Failed to contact AI backend")
                            .put("details", tex.getMessage()));
        } catch (Exception ex) {
            logger.error("Error calling n8n webhook (multipart): {}", ex.getMessage(), ex);
            return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
                    .body(objectMapper.createObjectNode()
                            .put("error", "Failed to contact AI backend")
                            .put("details", ex.getMessage()));
        }
    }

    private String mask(String value) {
        if (value == null) return "null";
        int n = value.length();
        if (n <= 8) return "*".repeat(n);
        return value.substring(0, 4) + "***" + value.substring(n - 4);
    }

    private String getString(JsonNode node, String... keys) {
        if (node == null) return null;
        for (String k : keys) {
            JsonNode v = node.get(k);
            if (v != null && !v.isNull()) {
                return v.asText();
            }
        }
        return null;
    }

    /**
     * Builds a URL with query parameters from either a Map or JsonNode payload.
     * @param baseUrl The base URL to append parameters to
     * @param formFields Optional map of form fields to append as query params
     * @param payload Optional JsonNode payload to extract query params from
     * @return Complete URL with query parameters
     */
    private String buildUrlWithQueryParams(String baseUrl, Map<String, String> formFields, JsonNode payload) {
        StringBuilder urlWithParams = new StringBuilder(baseUrl);
        boolean firstParam = !baseUrl.contains("?");

        // Add formFields as query parameters (priority over payload)
        if (formFields != null && !formFields.isEmpty()) {
            for (Map.Entry<String, String> entry : formFields.entrySet()) {
                if (StringUtils.hasText(entry.getKey()) && entry.getValue() != null) {
                    urlWithParams.append(firstParam ? "?" : "&");
                    urlWithParams.append(entry.getKey()).append("=")
                            .append(java.net.URLEncoder.encode(entry.getValue(), java.nio.charset.StandardCharsets.UTF_8));
                    firstParam = false;
                }
            }
        } else if (payload != null && payload.isObject()) {
            // If no formFields, extract from payload
            java.util.Iterator<Map.Entry<String, JsonNode>> it = payload.fields();
            while (it.hasNext()) {
                Map.Entry<String, JsonNode> entry = it.next();
                if (StringUtils.hasText(entry.getKey()) && entry.getValue() != null && !entry.getValue().isNull()) {
                    String value = entry.getValue().isValueNode() ? entry.getValue().asText() : entry.getValue().toString();
                    urlWithParams.append(firstParam ? "?" : "&");
                    urlWithParams.append(entry.getKey()).append("=")
                            .append(java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8));
                    firstParam = false;
                }
            }
        }

        return urlWithParams.toString();
    }
}
