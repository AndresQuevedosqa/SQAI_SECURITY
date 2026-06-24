package com.kraken.services.v1;


import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.requests.v1.TestCasePrioritizeRequestDTO;
import com.kraken.dto.responses.v1.TestCasePrioritizeResponseDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import java.util.Collections;

@Service
@RequiredArgsConstructor
public class TestCasePrioritizeService {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${TEST_CASE_PRIORITIZE_ENDPOINT:}")
    private String syncEndpoint;

    @Value("${AI_BACKEND_API_KEY}")
    private String apiKey;

    @Value("${AI_BACKEND_API_KEY_HEADER_NAME:X-API-KEY}")
    private String apiKeyHeaderName;

    @Value("${TEST_CASE_PRIORITIZE_TIMEOUT_MS:2000000}")
    private int prioritizeTimeoutMs;

    public TestCasePrioritizeResponseDTO prioritize(java.util.List<TestCasePrioritizeRequestDTO> requestList) {
        if (syncEndpoint == null || syncEndpoint.isBlank()) {
            throw new IllegalStateException("TEST_CASE_PRIORITIZE_ENDPOINT is not configured");
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.set(apiKeyHeaderName, apiKey);

        HttpEntity<java.util.List<TestCasePrioritizeRequestDTO>> entity = new HttpEntity<>(requestList, headers);
        try {
            ResponseEntity<String> response = restTemplate.exchange(
                syncEndpoint,
                HttpMethod.POST,
                entity,
                String.class
            );
            if (response.getStatusCode().is2xxSuccessful()) {
                String body = response.getBody();
                if (body != null && body.trim().startsWith("[")) {
                    // Si la respuesta es un array, tomar el primer elemento
                    TestCasePrioritizeResponseDTO[] arr = objectMapper.readValue(body, TestCasePrioritizeResponseDTO[].class);
                    if (arr.length > 0) {
                        return arr[0];
                    } else {
                        throw new RuntimeException("Empty array response from prioritize endpoint");
                    }
                } else {
                    return objectMapper.readValue(body, TestCasePrioritizeResponseDTO.class);
                }
            } else {
                String errorMsg = String.format("Error from prioritize endpoint: %s - %s", response.getStatusCode(), response.getBody());
                logError(errorMsg, null);
                throw new RuntimeException(errorMsg);
            }
        } catch (HttpStatusCodeException ex) {
            String errorBody = ex.getResponseBodyAsString();
            String msg = String.format("HTTP error from prioritize endpoint: %s - %s", ex.getStatusCode(), errorBody);
            logError(msg, ex);
            throw new RuntimeException(msg, ex);
        } catch (Exception ex) {
            String msg = String.format("Unexpected error calling prioritize endpoint: %s [%s]", ex.getMessage(), ex.getClass().getSimpleName());
            logError(msg, ex);
            throw new RuntimeException(msg, ex);
        }

    }

    private void logError(String message, Exception ex) {
        // Puedes cambiar esto por un logger real
        System.err.println("[TestCasePrioritizeService] " + message);
        if (ex != null) {
            ex.printStackTrace();
        }
    }
}
