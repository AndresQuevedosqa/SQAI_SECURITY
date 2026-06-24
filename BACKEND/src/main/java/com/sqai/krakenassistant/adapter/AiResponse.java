package com.sqai.krakenassistant.adapter;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * Respuesta completa del LLM (contrato D-T-L).
 */
public class AiResponse {

    @JsonProperty("steps")
    private List<AiStep> steps;

    // Texto raw del LLM para auditoría
    private String raw;

    public AiResponse() {}

    public List<AiStep> getSteps() { return steps; }
    public void setSteps(List<AiStep> steps) { this.steps = steps; }

    public String getRaw() { return raw; }
    public void setRaw(String raw) { this.raw = raw; }
}