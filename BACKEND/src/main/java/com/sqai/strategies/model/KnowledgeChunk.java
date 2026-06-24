package com.sqai.strategies.model;

import java.util.Map;

public class KnowledgeChunk {
    private String chunkId;
    private String content;
    private float[] embedding;
    private Map<String, Object> metadata;
    private Long orgId;
    private Long clientId;
    private Long productId;
    private Long moduleId;

    public KnowledgeChunk() {}

    public KnowledgeChunk(String chunkId, String content, float[] embedding, Map<String, Object> metadata) {
        this.chunkId = chunkId;
        this.content = content;
        this.embedding = embedding;
        this.metadata = metadata;
    }

    public String getChunkId() { return chunkId; }
    public void setChunkId(String chunkId) { this.chunkId = chunkId; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public float[] getEmbedding() { return embedding; }
    public void setEmbedding(float[] embedding) { this.embedding = embedding; }

    public Map<String, Object> getMetadata() { return metadata; }
    public void setMetadata(Map<String, Object> metadata) { this.metadata = metadata; }

    public Long getOrgId() { return orgId; }
    public void setOrgId(Long orgId) { this.orgId = orgId; }

    public Long getClientId() { return clientId; }
    public void setClientId(Long clientId) { this.clientId = clientId; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public Long getModuleId() { return moduleId; }
    public void setModuleId(Long moduleId) { this.moduleId = moduleId; }
}
