package com.sqai.strategies.dto;

import java.util.List;

public class AnalysisHistorialResponse {
    private List<AnalysisStatusResponse> items;
    private long total;
    private int page;
    private int size;

    public AnalysisHistorialResponse() {}

    public AnalysisHistorialResponse(List<AnalysisStatusResponse> items, long total, int page, int size) {
        this.items = items;
        this.total = total;
        this.page = page;
        this.size = size;
    }

    public List<AnalysisStatusResponse> getItems() { return items; }
    public void setItems(List<AnalysisStatusResponse> items) { this.items = items; }

    public long getTotal() { return total; }
    public void setTotal(long total) { this.total = total; }

    public int getPage() { return page; }
    public void setPage(int page) { this.page = page; }

    public int getSize() { return size; }
    public void setSize(int size) { this.size = size; }
}
