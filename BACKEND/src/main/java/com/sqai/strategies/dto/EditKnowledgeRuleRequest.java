package com.sqai.strategies.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class EditKnowledgeRuleRequest {

    @Size(max = 255)
    private String title;

    @NotBlank(message = "content es requerido")
    @Size(min = 30, message = "content debe tener al menos 30 caracteres")
    private String content;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
}
