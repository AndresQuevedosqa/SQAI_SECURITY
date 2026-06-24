package com.sqai.strategies.service;

import com.sqai.strategies.dto.N8NPayload;
import com.sqai.strategies.exception.N8NInvalidResponseException;
import com.sqai.strategies.exception.N8NServiceException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.ResourceAccessException;

import java.time.Duration;
import java.util.Map;

@Service
public class N8NOrchestrationService {
    private final N8nClient n8nClient;
    private final ResponseValidator responseValidator;

    @Value("${feat10.n8n.timeout-minutes:5}")
    private int defaultTimeoutMinutes;

    @Autowired
    public N8NOrchestrationService(N8nClient n8nClient, ResponseValidator responseValidator) {
        this.n8nClient = n8nClient;
        this.responseValidator = responseValidator;
    }

    /**
     * Invoca un workflow N8N genérico (generación de estrategias).
     */
    public String invokeWorkflow(String workflowId, Object payload) {
        if (!(payload instanceof Map)) {
            throw new IllegalArgumentException("El payload debe ser un Map<String, Object>");
        }
        return n8nClient.generateStrategy((Map<String, Object>) payload);
    }

    /**
     * Llama al webhook de risk analysis con timeout configurable.
     * Lanza N8NServiceException si N8N no está disponible.
     * Lanza N8NInvalidResponseException si la respuesta no cumple el contrato.
     */
    public String callWithTimeout(N8NPayload payload, Duration timeout) {
        int timeoutSeconds = (int) timeout.getSeconds();
        String response;
        try {
            response = n8nClient.callRiskAnalysisWebhook(payload, timeoutSeconds);
        } catch (ResourceAccessException e) {
            throw new N8NServiceException("N8N no disponible o timeout superado: " + e.getMessage(), e);
        } catch (Exception e) {
            throw new N8NServiceException("Error al invocar N8N: " + e.getMessage(), e);
        }
        if (!responseValidator.isValid(response)) {
            throw new N8NInvalidResponseException(
                "Respuesta de N8N no cumple el contrato esperado (globalScore 1-5 + risks[]): " + response);
        }
        return response;
    }

    public Duration getDefaultTimeout() {
        return Duration.ofMinutes(defaultTimeoutMinutes);
    }
}
