package com.kraken.services.v1;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SelfHealingDomainEventPublisher {

    private static final Logger logger = LoggerFactory.getLogger(SelfHealingDomainEventPublisher.class);

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${selfhealing.events.enabled:false}")
    private boolean eventsEnabled;

    @Value("${selfhealing.events.endpoint:}")
    private String eventsEndpoint;

    @Value("${selfhealing.events.api-key:}")
    private String eventsApiKey;

    @Value("${selfhealing.events.api-key-header-name:X-API-KEY}")
    private String eventsApiKeyHeaderName;

    public void publish(String eventName, Map<String, Object> payload) {
        if (!eventsEnabled) {
            return;
        }
        if (eventsEndpoint == null || eventsEndpoint.isBlank()) {
            logger.debug("Skipping self-healing domain event publication because endpoint is not configured");
            return;
        }

        try {
            Map<String, Object> envelope = new LinkedHashMap<>();
            envelope.put("event_name", eventName);
            envelope.put("occurred_at", LocalDateTime.now());
            envelope.put("payload", payload == null ? Map.of() : payload);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));
            if (eventsApiKey != null && !eventsApiKey.isBlank()) {
                headers.set(eventsApiKeyHeaderName, eventsApiKey);
                headers.setBearerAuth(eventsApiKey);
            }

            HttpEntity<String> request = new HttpEntity<>(objectMapper.writeValueAsString(envelope), headers);
            ResponseEntity<String> response = restTemplate.postForEntity(eventsEndpoint, request, String.class);

            if (!response.getStatusCode().is2xxSuccessful()) {
                logger.warn("Self-healing domain event '{}' returned non-2xx status: {}", eventName,
                        response.getStatusCode().value());
            }
        } catch (Exception ex) {
            logger.warn("Failed to publish self-healing domain event '{}': {}", eventName, ex.getMessage());
        }
    }
}