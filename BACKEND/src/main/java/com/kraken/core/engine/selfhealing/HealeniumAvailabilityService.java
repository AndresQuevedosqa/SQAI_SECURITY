package com.kraken.core.engine.selfhealing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Service
public class HealeniumAvailabilityService {

    private final boolean healeniumEnabled;
    private final String healeniumBackendUrl;

    public HealeniumAvailabilityService(
            @Value("${healenium.enabled:false}") boolean healeniumEnabled,
            @Value("${healenium.backend.url:http://localhost:7878}") String healeniumBackendUrl) {
        this.healeniumEnabled = healeniumEnabled;
        this.healeniumBackendUrl = healeniumBackendUrl;
    }

    public boolean isSelfHealingAvailable() {
        if (!healeniumEnabled) {
            return false;
        }

        String healthUrl = buildHealthUrl(healeniumBackendUrl);
        try {
            HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(2))
                    .build();
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(healthUrl))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();

            HttpResponse<Void> response = client.send(request, HttpResponse.BodyHandlers.discarding());
            return response.statusCode() >= 200 && response.statusCode() < 400;
        } catch (Exception ex) {
            return false;
        }
    }

    private String buildHealthUrl(String baseUrl) {
        if (baseUrl.endsWith("/")) {
            return baseUrl + "actuator/health";
        }
        return baseUrl + "/actuator/health";
    }
}
