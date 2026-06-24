package com.sqai.krakenassistant.matcher;

import com.sqai.krakenassistant.dto.GeneratedStep;
import java.util.List;

public class MappingResult {

    private final List<GeneratedStep> steps;
    private final int mappedCount;
    private final int ambiguousCount;
    private final int unmappedCount;

    public MappingResult(List<GeneratedStep> steps, int mappedCount,
                         int ambiguousCount, int unmappedCount) {
        this.steps = steps;
        this.mappedCount = mappedCount;
        this.ambiguousCount = ambiguousCount;
        this.unmappedCount = unmappedCount;
    }

    public List<GeneratedStep> getSteps() { return steps; }
    public int getMappedCount() { return mappedCount; }
    public int getAmbiguousCount() { return ambiguousCount; }
    public int getUnmappedCount() { return unmappedCount; }
}