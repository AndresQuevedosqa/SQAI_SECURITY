package com.sqai.strategies.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class ResponseValidator {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    /**
     * Valida que la respuesta JSON de N8N contiene los campos obligatorios
     * y que globalScore está en rango [1, 5] (contrato §5.6 FEAT-10).
     */
    public boolean isValid(String response) {
        if (response == null || response.isBlank()) {
            return false;
        }
        try {
            JsonNode root = MAPPER.readTree(response);
            if (!root.has("globalScore") || !root.has("risks")) {
                return false;
            }
            int score = root.get("globalScore").asInt(-1);
            if (score < 1 || score > 5) {
                return false;
            }
            return root.get("risks").isArray();
        } catch (Exception e) {
            return false;
        }
    }
}
