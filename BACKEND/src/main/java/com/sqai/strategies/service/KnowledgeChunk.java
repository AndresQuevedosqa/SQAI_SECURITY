package com.sqai.strategies.service;

import java.util.Map;

public class KnowledgeChunk {
    private String chunkId;
    private String content;
    private float[] embedding;
    private Map<String, Object> metadata;
    private String status;

    public KnowledgeChunk() {}

    public KnowledgeChunk(String chunkId, String content, float[] embedding, Map<String, Object> metadata) {
        this.chunkId = chunkId;
        this.content = content;
        this.embedding = embedding;
        this.metadata = metadata;
    }

    public String getChunkId() {
        return chunkId;
    }

    public void setChunkId(String chunkId) {
        this.chunkId = chunkId;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public float[] getEmbedding() {
        return embedding;
    }

    public void setEmbedding(float[] embedding) {
        this.embedding = embedding;
    }

    public Map<String, Object> getMetadata() {
        return metadata;
    }

    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
}
