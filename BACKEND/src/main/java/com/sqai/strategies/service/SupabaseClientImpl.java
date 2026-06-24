package com.sqai.strategies.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import com.sqai.strategies.model.KnowledgeChunk;

@Service
public class SupabaseClientImpl implements SupabaseClient {

    private final RestTemplate restTemplate;
    private final ObjectMapper objectMapper;

    @Value("${supabase.url}")
    private String supabaseUrl;

    @Value("${supabase.service-role-key}")
    private String supabaseApiKey;

    public SupabaseClientImpl() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(10_000);
        this.restTemplate = new RestTemplate(factory);
        this.objectMapper = new ObjectMapper();
    }

    @Override
    public void upsertChunks(List<KnowledgeChunk> chunks) {
        String url = supabaseUrl + "/rest/v1/rpc/upsert_chunks";
        Map<String, Object> body = new HashMap<>();
        if (chunks.isEmpty()) return;
        String orgId = (String) chunks.get(0).getMetadata().getOrDefault("orgId", "");
        body.put("org_id", orgId);
        List<Map<String, Object>> chunkList = new ArrayList<>();
        for (KnowledgeChunk chunk : chunks) {
            Map<String, Object> c = new HashMap<>();
            c.put("chunk_id", chunk.getChunkId());
            c.put("content", chunk.getContent());
            c.put("embedding", chunk.getEmbedding());
            c.put("metadata", chunk.getMetadata());
            chunkList.add(c);
        }
        body.put("chunks", chunkList);
        HttpHeaders headers = buildHeaders();
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        restTemplate.exchange(url, HttpMethod.POST, entity, String.class);
    }

    @Override
    public void markChunksObsolete(List<String> chunkIds, String orgId) {
        String url = supabaseUrl + "/rest/v1/rpc/mark_chunks_obsolete";
        Map<String, Object> body = new HashMap<>();
        body.put("org_id", orgId);
        body.put("chunk_ids", chunkIds);
        HttpHeaders headers = buildHeaders();
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        restTemplate.exchange(url, HttpMethod.POST, entity, String.class);
    }

    @Override
    public void markChunksInconsistent(List<String> chunkIds, String orgId) {
        String url = supabaseUrl + "/rest/v1/rpc/mark_chunks_inconsistent";
        Map<String, Object> body = new HashMap<>();
        body.put("org_id", orgId);
        body.put("chunk_ids", chunkIds);
        HttpHeaders headers = buildHeaders();
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        restTemplate.exchange(url, HttpMethod.POST, entity, String.class);
    }

    @Override
    public List<KnowledgeChunk> searchSimilar(float[] queryEmb, String orgId, String clientId, String productId, String moduleId, int topK) {
        String url = supabaseUrl + "/rest/v1/rpc/search_similar_chunks";
        Map<String, Object> body = new HashMap<>();
        body.put("org_id", orgId);
        body.put("embedding", queryEmb);
        body.put("client_id", clientId);
        body.put("product_id", productId);
        body.put("module_id", moduleId);
        body.put("top_k", topK);
        HttpHeaders headers = buildHeaders();
        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);
        ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.POST, entity, String.class);
        try {
            List<Map<String, Object>> result = objectMapper.readValue(response.getBody(), List.class);
            List<KnowledgeChunk> chunks = new ArrayList<>();
            for (Map<String, Object> map : result) {
                KnowledgeChunk chunk = new KnowledgeChunk();
                chunk.setChunkId((String) map.get("chunk_id"));
                chunk.setContent((String) map.get("content"));
                chunk.setMetadata((Map<String, Object>) map.get("metadata"));
                // Nota: el embedding y score pueden requerir parseo especial
                chunks.add(chunk);
            }
            return chunks;
        } catch (Exception e) {
            throw new RuntimeException("Error parsing Supabase response", e);
        }
    }

    @Override
    public List<KnowledgeChunk> listChunksByOrg(String orgId, int topK) {
        String url = supabaseUrl + "/rest/v1/knowledge_chunks"
            + "?org_id=eq." + orgId
            + "&is_obsolete=eq.false"
            + "&inconsistency_flag=eq.false"
            + "&select=chunk_id,content,metadata"
            + "&limit=" + topK;
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("apikey", supabaseApiKey);
        headers.set("Authorization", "Bearer " + supabaseApiKey);
        HttpEntity<Void> entity = new HttpEntity<>(headers);
        try {
            ResponseEntity<String> response = restTemplate.exchange(url, HttpMethod.GET, entity, String.class);
            List<Map<String, Object>> result = objectMapper.readValue(response.getBody(), List.class);
            List<KnowledgeChunk> chunks = new ArrayList<>();
            for (Map<String, Object> map : result) {
                KnowledgeChunk chunk = new KnowledgeChunk();
                chunk.setChunkId((String) map.get("chunk_id"));
                chunk.setContent((String) map.get("content"));
                chunk.setMetadata((Map<String, Object>) map.get("metadata"));
                chunks.add(chunk);
            }
            return chunks;
        } catch (Exception e) {
            throw new RuntimeException("Error querying Supabase knowledge_chunks table", e);
        }
    }

    private HttpHeaders buildHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("apikey", supabaseApiKey);
        headers.set("Authorization", "Bearer " + supabaseApiKey);
        headers.set("Prefer", "return=representation");
        return headers;
    }
}
