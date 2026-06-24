package com.sqai.strategies.dto;

/**
 * Vista administrativa de un chunk — expone solo chunkId y sourceSummary (≤500 chars).
 * NG-05: embedding y content completo nunca se exponen.
 */
public class KnowledgeChunkSummary {
    private String chunkId;
    private String sourceSummary;

    public KnowledgeChunkSummary() {}

    public KnowledgeChunkSummary(String chunkId, String sourceSummary) {
        this.chunkId = chunkId;
        this.sourceSummary = sourceSummary;
    }

    public String getChunkId() { return chunkId; }
    public String getSourceSummary() { return sourceSummary; }
}
