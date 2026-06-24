package com.sqai.strategies.dto;

import java.util.List;
import java.util.Map;

public class KnowledgeRuleListResponse {

    private List<KnowledgeRuleDTO> items;
    private long total;
    private int page;
    private int size;
    private long activeCount;
    private long inconsistentCount;
    private Map<String, Long> accessLevelBreakdown;

    public KnowledgeRuleListResponse(List<KnowledgeRuleDTO> items, long total, int page, int size,
                                     long activeCount, long inconsistentCount,
                                     Map<String, Long> accessLevelBreakdown) {
        this.items = items;
        this.total = total;
        this.page = page;
        this.size = size;
        this.activeCount = activeCount;
        this.inconsistentCount = inconsistentCount;
        this.accessLevelBreakdown = accessLevelBreakdown;
    }

    public List<KnowledgeRuleDTO> getItems() { return items; }
    public long getTotal() { return total; }
    public int getPage() { return page; }
    public int getSize() { return size; }
    public long getActiveCount() { return activeCount; }
    public long getInconsistentCount() { return inconsistentCount; }
    public Map<String, Long> getAccessLevelBreakdown() { return accessLevelBreakdown; }
}
