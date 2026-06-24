package com.sqai.krakenassistant.adapter;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * Paso individual tal como lo devuelve el LLM (contrato AiResponse — D-T-L).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AiStep {

    @JsonProperty("order")
    private int order;

    @JsonProperty("text")
    private String text;

    // Hint del LLM sobre la acción del catálogo — opcional
    @JsonProperty("suggested_action_label")
    private String suggestedActionLabel;

    public AiStep() {}

    public int getOrder() { return order; }
    public void setOrder(int order) { this.order = order; }

    public String getText() { return text; }
    public void setText(String text) { this.text = text; }

    public String getSuggestedActionLabel() { return suggestedActionLabel; }
    public void setSuggestedActionLabel(String suggestedActionLabel) {
        this.suggestedActionLabel = suggestedActionLabel;
    }
}