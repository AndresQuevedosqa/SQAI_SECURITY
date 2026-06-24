package com.sqai.strategies.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;

public class SupabaseConnectionTest {
    public static void main(String[] args) {
        String supabaseUrl = System.getenv().getOrDefault("SUPABASE_URL", "https://embeddings-dev.sqasa.co");
        String serviceRoleKey = System.getenv().getOrDefault("SUPABASE_SERVICE_ROLE_KEY", "");
        String endpoint = supabaseUrl + "/rest/v1/rpc/upsert_chunks";

        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.set("apikey", serviceRoleKey);
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Prefer", "return=representation");

        String testBody = "{\"org_id\":\"test-org\",\"chunks\":[{\"chunk_id\":\"test1\",\"content\":\"test\",\"embedding\":[0.1,0.2],\"metadata\":{}}]}";
        HttpEntity<String> entity = new HttpEntity<>(testBody, headers);
        try {
            ResponseEntity<String> response = restTemplate.postForEntity(endpoint, entity, String.class);
            System.out.println("Status: " + response.getStatusCode());
            System.out.println("Body: " + response.getBody());
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
        }
    }
}
