package com.sqai.strategies.service;

import com.sqai.strategies.dto.N8NPayload;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@Component
public class N8nClient {
    @Value("${ai.strategy.backend.endpoint}")
    private String aiBackendEndpoint;

    @Value("${ai.strategy.backend.api-key}")
    private String aiBackendApiKey;

    @Value("${ai.strategy.backend.api-key-header-name:X-API-KEY}")
    private String apiKeyHeaderName;

    @Value("${feat10.n8n.risk-webhook-url:https://workflows-dev.sqasa.co/webhook/dev/v1/risks/forecast}")
    private String riskWebhookUrl;

    @Value("${feat10.n8n.api-key:${AI_BACKEND_API_KEY:dev-key}}")
    private String riskApiKey;

    @Value("${feat10.n8n.api-key-header-name:X-API-KEY}")
    private String riskApiKeyHeaderName;

    public String generateStrategy(Map<String, Object> payload) {
        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(apiKeyHeaderName, aiBackendApiKey);
        headers.setBearerAuth(aiBackendApiKey);

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);
        ResponseEntity<String> response = restTemplate.postForEntity(aiBackendEndpoint, entity, String.class);
        return response.getBody();
    }

    public String callRiskAnalysisWebhook(N8NPayload payload, int timeoutSeconds) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        int timeoutMs = timeoutSeconds * 1000;
        factory.setConnectTimeout(timeoutMs);
        factory.setReadTimeout(timeoutMs);

        RestTemplate restTemplate = new RestTemplate(factory);
        restTemplate.getMessageConverters().removeIf(c -> c instanceof StringHttpMessageConverter);
        restTemplate.getMessageConverters().add(0, new StringHttpMessageConverter(StandardCharsets.UTF_8));
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set(riskApiKeyHeaderName, riskApiKey);

        HttpEntity<N8NPayload> entity = new HttpEntity<>(payload, headers);
        ResponseEntity<String> response = restTemplate.postForEntity(riskWebhookUrl, entity, String.class);
        return response.getBody();
    }
}
