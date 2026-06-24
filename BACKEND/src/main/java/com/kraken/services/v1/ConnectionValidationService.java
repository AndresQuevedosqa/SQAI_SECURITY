package com.kraken.services.v1;

import com.kraken.dto.responses.v1.ConnectionTestResult;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class ConnectionValidationService {

    public static final String MESSAGE_SUCCESS = "Conexión activa y funcionando";
    public static final String MESSAGE_INVALID_CREDENTIALS = "Credenciales inválidas o expiradas.";
    public static final String MESSAGE_TIMEOUT = "No se pudo alcanzar el servidor en el tiempo esperado. Verifica la URL base e intenta de nuevo.";
    public static final String MESSAGE_SERVER_UNAVAILABLE = "El servidor no está disponible en este momento.";

    @Qualifier("validationHttpClient")
    private final RestTemplate validationHttpClient;

    public ConnectionTestResult test(String provider, String baseUrl, String secret, String email) {
        String url = buildValidationUrl(provider, baseUrl);
        HttpEntity<Void> request = new HttpEntity<>(buildHeaders(provider, secret, email));

        try {
            ResponseEntity<String> response = validationHttpClient.exchange(url, HttpMethod.GET, request, String.class);
            return mapStatusCode(response.getStatusCode().value());
        } catch (HttpStatusCodeException ex) {
            return mapStatusCode(ex.getStatusCode().value());
        } catch (ResourceAccessException ex) {
            return new ConnectionTestResult(false, MESSAGE_TIMEOUT);
        }
    }

    private String buildValidationUrl(String provider, String baseUrl) {
        String normalizedBaseUrl = baseUrl == null ? "" : baseUrl.replaceAll("/+$", "");

        if ("jira".equalsIgnoreCase(provider)) {
            return normalizedBaseUrl + "/rest/api/3/myself";
        }
        if ("azure_devops".equalsIgnoreCase(provider)) {
            return normalizedBaseUrl + "/_apis/projects?api-version=7.1";
        }

        throw new IllegalArgumentException("Unsupported provider: " + provider);
    }

    private HttpHeaders buildHeaders(String provider, String secret, String email) {
        HttpHeaders headers = new HttpHeaders();
        headers.setAccept(java.util.List.of(MediaType.APPLICATION_JSON));

        String rawCredential;
        if ("jira".equalsIgnoreCase(provider)) {
            rawCredential = (email == null ? "" : email) + ":" + secret;
        } else if ("azure_devops".equalsIgnoreCase(provider)) {
            rawCredential = ":" + secret;
        } else {
            throw new IllegalArgumentException("Unsupported provider: " + provider);
        }

        String basic = Base64.getEncoder().encodeToString(rawCredential.getBytes(StandardCharsets.UTF_8));
        headers.set(HttpHeaders.AUTHORIZATION, "Basic " + basic);
        return headers;
    }

    private ConnectionTestResult mapStatusCode(int statusCode) {
        if (statusCode == 200) {
            return new ConnectionTestResult(true, MESSAGE_SUCCESS);
        }
        if (statusCode == 401) {
            return new ConnectionTestResult(false, MESSAGE_INVALID_CREDENTIALS);
        }
        if (statusCode == 503 || statusCode == 504) {
            return new ConnectionTestResult(false, MESSAGE_SERVER_UNAVAILABLE);
        }
        if (statusCode >= 400) {
            return new ConnectionTestResult(false, "Error del proveedor: HTTP " + statusCode);
        }
        return new ConnectionTestResult(false, "Error del proveedor: HTTP " + statusCode);
    }
}
