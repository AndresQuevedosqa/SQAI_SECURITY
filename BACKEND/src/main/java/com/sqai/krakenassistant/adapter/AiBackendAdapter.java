package com.sqai.krakenassistant.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sqai.krakenassistant.service.KrakenAiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.http.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import jakarta.annotation.PostConstruct;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import java.io.IOException;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Adaptador que invoca el endpoint LLM de FEAT-14.
 * Usa su propio RestTemplate (krakenAssistantRestTemplate) — aislado del @Primary (D-T-F).
 * Valida la AiResponse según el contrato D-T-L:
 *   - steps no nulos
 *   - orden secuencial sin gaps
 *   - text no vacío
 *   - idioma español (heurística stopwords)
 *
 * Desactivado cuando kraken-assistant.ai.mock-enabled=true (BE-14).
 */
@Component
@ConditionalOnProperty(name = "kraken-assistant.ai.mock-enabled", havingValue = "false", matchIfMissing = true)
public class AiBackendAdapter {

    private static final Logger log = LoggerFactory.getLogger(AiBackendAdapter.class);

    private static final Set<String> SPANISH_STOPWORDS = Set.of(
            "el", "la", "los", "las", "de", "en", "que", "se", "un", "una",
            "con", "para", "por", "del", "al", "es", "su", "le", "lo", "hay",
            "como", "más", "pero", "si", "no", "ya", "yo"
    );

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${kraken-assistant.ai.endpoint}")
    private String aiEndpoint;

    @Value("${kraken-assistant.ai.api-key}")
    private String apiKey;

    @Value("${kraken-assistant.ai.api-key-header-name:X-API-KEY}")
    private String apiKeyHeaderName;

    @Value("classpath:/prompts/kraken-assistant-es.txt")
    private Resource promptTemplateResource;

    private String systemPrompt;

    public AiBackendAdapter(
            @Qualifier("krakenAssistantRestTemplate") RestTemplate restTemplate,
            ObjectMapper objectMapper) {
        this.restTemplate = restTemplate;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    void loadPromptTemplate() throws IOException {
        this.systemPrompt = promptTemplateResource.getContentAsString(StandardCharsets.UTF_8);
    }

    /**
     * Llama al LLM y retorna una AiResponse validada.
     *
     * @throws KrakenAiException KRAKEN_AI_007 si timeout, KRAKEN_AI_008 si error de integración,
     *                           KRAKEN_AI_004 si la respuesta es inválida.
     */
    public AiResponse generateSteps(String maskedText, String inputType) {
        HttpHeaders headers = buildHeaders();
        Map<String, Object> body = buildRequestBody(maskedText, inputType);
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

        String rawResponse;
        try {
            ResponseEntity<String> response = restTemplate.postForEntity(aiEndpoint, entity, String.class);
            rawResponse = response.getBody();
        } catch (ResourceAccessException e) {
            boolean isTimeout = e.getCause() instanceof SocketTimeoutException
                    || (e.getMessage() != null && e.getMessage().toLowerCase().contains("timed out"));
            if (isTimeout) {
                log.warn("FEAT-14 AI timeout calling {}", aiEndpoint);
                throw new KrakenAiException("KRAKEN_AI_007_AI_TIMEOUT", HttpStatus.GATEWAY_TIMEOUT,
                        "LLM timeout after configured limit");
            }
            log.error("FEAT-14 AI integration error: {}", e.getMessage());
            throw new KrakenAiException("KRAKEN_AI_008_INTEGRATION_ERROR", HttpStatus.BAD_GATEWAY,
                    "AI backend unreachable: " + e.getMessage());
        } catch (HttpStatusCodeException e) {
            log.error("FEAT-14 AI HTTP error {}: {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new KrakenAiException("KRAKEN_AI_008_INTEGRATION_ERROR", HttpStatus.BAD_GATEWAY,
                    "AI backend returned HTTP " + e.getStatusCode());
        }

        return parseAndValidate(rawResponse);
    }

    private HttpHeaders buildHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(List.of(MediaType.APPLICATION_JSON));
        // Dual auth — misma convención que AiProxyService y N8nClient
        headers.set(apiKeyHeaderName, apiKey);
        headers.setBearerAuth(apiKey);
        return headers;
    }

    private Map<String, Object> buildRequestBody(String maskedText, String inputType) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("system", systemPrompt);
        body.put("user", maskedText);
        body.put("input_type", inputType);
        body.put("language", "es");
        return body;
    }

    private AiResponse parseAndValidate(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) {
            throw new KrakenAiException("KRAKEN_AI_004_AI_INVALID_RESPONSE", HttpStatus.BAD_GATEWAY,
                    "LLM returned empty response");
        }

        AiResponse aiResponse;
        try {
            aiResponse = objectMapper.readValue(rawResponse, AiResponse.class);
        } catch (Exception e) {
            log.warn("FEAT-14 failed to deserialize AiResponse: {}", e.getMessage());
            throw new KrakenAiException("KRAKEN_AI_004_AI_INVALID_RESPONSE", HttpStatus.BAD_GATEWAY,
                    "LLM response is not valid JSON");
        }

        aiResponse.setRaw(rawResponse);

        List<AiStep> steps = aiResponse.getSteps();
        if (steps == null) {
            throw new KrakenAiException("KRAKEN_AI_004_AI_INVALID_RESPONSE", HttpStatus.BAD_GATEWAY,
                    "LLM response missing 'steps' field");
        }

        // Empty steps is allowed (LLM couldn't generate — service decides outcome)
        if (steps.isEmpty()) return aiResponse;

        // Validate sequential order: 1, 2, 3, ... without gaps
        for (int i = 0; i < steps.size(); i++) {
            AiStep step = steps.get(i);
            if (step.getOrder() != i + 1) {
                log.warn("FEAT-14 non-sequential step order at index {}: got {}", i, step.getOrder());
                throw new KrakenAiException("KRAKEN_AI_004_AI_INVALID_RESPONSE", HttpStatus.BAD_GATEWAY,
                        "LLM returned non-sequential step order");
            }
            if (step.getText() == null || step.getText().isBlank()) {
                throw new KrakenAiException("KRAKEN_AI_004_AI_INVALID_RESPONSE", HttpStatus.BAD_GATEWAY,
                        "LLM returned step with empty text at order " + step.getOrder());
            }
        }

        // Validate language: at least one step must contain a Spanish stopword
        if (!isMostlySpanish(steps)) {
            log.warn("FEAT-14 LLM response appears to be non-Spanish");
            throw new KrakenAiException("KRAKEN_AI_004_AI_INVALID_RESPONSE", HttpStatus.BAD_GATEWAY,
                    "LLM response language is not Spanish");
        }

        return aiResponse;
    }

    private boolean isMostlySpanish(List<AiStep> steps) {
        long spanishCount = steps.stream()
                .filter(s -> s.getText() != null)
                .filter(s -> containsSpanishStopword(s.getText().toLowerCase()))
                .count();
        // Al menos la mitad de los pasos deben contener stopwords en español
        return spanishCount >= Math.max(1, steps.size() / 2);
    }

    private boolean containsSpanishStopword(String text) {
        for (String word : text.split("\\s+")) {
            String clean = word.replaceAll("[^a-záéíóúñü]", "");
            if (SPANISH_STOPWORDS.contains(clean)) return true;
        }
        return false;
    }
}
