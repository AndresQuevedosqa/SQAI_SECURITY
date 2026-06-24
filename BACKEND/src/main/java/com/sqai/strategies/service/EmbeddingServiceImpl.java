package com.sqai.strategies.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

@Service
public class EmbeddingServiceImpl implements EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingServiceImpl.class);
    private static final int VECTOR_DIM = 1536;
    private static final String EMBEDDING_MODEL = "text-embedding-3-small";

    @Value("${feat10.n8n.embedding.url:disabled}")
    private String embeddingUrl;

    @Value("${ai.backend.api.key:disabled}")
    private String apiKey;

    @Override
    public float[] embed(String text) {
        if (embeddingUrl == null || embeddingUrl.isBlank() || "disabled".equalsIgnoreCase(embeddingUrl)) {
            log.warn("EmbeddingService: FEAT10_N8N_EMBEDDING_URL no configurada, retornando vector cero");
            return new float[VECTOR_DIM];
        }

        RestTemplate restTemplate = new RestTemplate();

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-API-KEY", apiKey);

        Map<String, String> body = Map.of("text", text, "model", EMBEDDING_MODEL);
        HttpEntity<Map<String, String>> request = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(embeddingUrl, request, Map.class);

            @SuppressWarnings("unchecked")
            List<Double> embedding = (List<Double>) response.getBody().get("embedding");

            float[] result = new float[embedding.size()];
            for (int i = 0; i < embedding.size(); i++) {
                result[i] = embedding.get(i).floatValue();
            }
            return result;
        } catch (Exception e) {
            log.error("EmbeddingService: error llamando N8N embedding proxy ({}), retornando vector cero", e.getMessage());
            return new float[VECTOR_DIM];
        }
    }
}
