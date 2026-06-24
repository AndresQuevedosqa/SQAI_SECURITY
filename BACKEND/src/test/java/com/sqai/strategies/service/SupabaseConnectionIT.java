package com.sqai.strategies.service;

import org.junit.jupiter.api.Test;
import org.springframework.http.*;
import org.springframework.web.client.RestTemplate;

import java.util.StringJoiner;

import static org.junit.jupiter.api.Assertions.*;

public class SupabaseConnectionIT {

    /** Genera un array JSON de 1536 floats con valor constante (simula embedding OpenAI). */
    private static String embedding1536(float value) {
        StringJoiner sj = new StringJoiner(",", "[", "]");
        for (int i = 0; i < 1536; i++) {
            sj.add(String.valueOf(value));
        }
        return sj.toString();
    }

    @Test
    public void testSupabaseConnection() {
        String supabaseUrl     = System.getenv().getOrDefault("SUPABASE_URL", "https://embeddings-dev.sqasa.co");
        String serviceRoleKey  = System.getenv().getOrDefault("SUPABASE_SERVICE_ROLE_KEY", "");
        String endpoint        = supabaseUrl + "/rest/v1/rpc/upsert_chunks";

        // org_id debe ser un UUID válido (la función lo castea a uuid para RLS)
        String testOrgId = System.getenv().getOrDefault("SUPABASE_TEST_ORG_ID", "00000000-0000-0000-0000-000000000001");

        RestTemplate restTemplate = new RestTemplate();
        HttpHeaders headers = new HttpHeaders();
        headers.set("apikey", serviceRoleKey);
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("Prefer", "return=representation");

        // embedding de 1536 dimensiones — requisito de la columna vector(1536)
        String embeddingJson = embedding1536(0.01f);
        String testBody = "{\"org_id\":\"" + testOrgId + "\","
                + "\"chunks\":[{\"chunk_id\":\"smoke-conn-test\","
                + "\"content\":\"connection smoke test\","
                + "\"embedding\":" + embeddingJson + ","
                + "\"metadata\":{}}]}";

        HttpEntity<String> entity = new HttpEntity<>(testBody, headers);
        ResponseEntity<String> response = restTemplate.postForEntity(endpoint, entity, String.class);
        assertEquals(HttpStatus.OK, response.getStatusCode(), "Supabase upsert_chunks should return 200 OK");
        assertNotNull(response.getBody(), "Response body should not be null");
        System.out.println("Supabase response: " + response.getBody());
    }
}
