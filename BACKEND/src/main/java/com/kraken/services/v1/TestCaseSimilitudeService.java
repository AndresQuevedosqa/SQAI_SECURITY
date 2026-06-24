package com.kraken.services.v1;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.requests.v1.TestCaseSimilitudeRequestDTO;
import com.kraken.dto.responses.v1.TestCaseSimilitudeResponseDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import java.util.Collections;
import java.util.List;

@Service
@RequiredArgsConstructor
public class TestCaseSimilitudeService {
    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${TEST_CASE_SIMILITUDE_ENDPOINT:}")
    private String similitudeEndpoint;

    @Value("${AI_BACKEND_API_KEY}")
    private String apiKey;

    @Value("${AI_BACKEND_API_KEY_HEADER_NAME:X-API-KEY}")
    private String apiKeyHeaderName;

    @Value("${TEST_CASE_SIMILITUDE_TIMEOUT_MS:1200000}")
    private int similitudeTimeoutMs;

    public TestCaseSimilitudeResponseDTO similitude(List<TestCaseSimilitudeRequestDTO> requestList) {
        if (similitudeEndpoint == null || similitudeEndpoint.isBlank()) {
            throw new IllegalStateException("TEST_CASE_SIMILITUDE_ENDPOINT is not configured");
        }
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        headers.set(apiKeyHeaderName, apiKey);

        HttpEntity<List<TestCaseSimilitudeRequestDTO>> entity = new HttpEntity<>(requestList, headers);
        try {
            ResponseEntity<String> response = restTemplate.exchange(
                similitudeEndpoint,
                HttpMethod.POST,
                entity,
                String.class
            );
            if (response.getStatusCode().is2xxSuccessful()) {
                String body = response.getBody();
                if (body != null && body.trim().startsWith("[")) {
                    TestCaseSimilitudeResponseDTO[] arr = objectMapper.readValue(body, TestCaseSimilitudeResponseDTO[].class);
                    if (arr.length > 0) {
                        return arr[0];
                    } else {
                        throw new RuntimeException("Empty array response from similitude endpoint");
                    }
                } else {
                    return objectMapper.readValue(body, TestCaseSimilitudeResponseDTO.class);
                }
            } else {
                String errorMsg = String.format("Error from similitude endpoint: %s - %s", response.getStatusCode(), response.getBody());
                logError(errorMsg, null);
                throw new RuntimeException(errorMsg);
            }
        } catch (HttpStatusCodeException ex) {
            String errorBody = ex.getResponseBodyAsString();
            String msg = String.format("HTTP error from similitude endpoint: %s - %s", ex.getStatusCode(), errorBody);
            logError(msg, ex);
            throw new RuntimeException(msg, ex);
        } catch (Exception ex) {
            String msg = String.format("Unexpected error calling similitude endpoint: %s [%s]", ex.getMessage(), ex.getClass().getSimpleName());
            logError(msg, ex);
            throw new RuntimeException(msg, ex);
        }
    }

    private void logError(String message, Exception ex) {
        System.err.println("[TestCaseSimilitudeService] " + message);
        if (ex != null) {
            ex.printStackTrace();
        }
    }
}
