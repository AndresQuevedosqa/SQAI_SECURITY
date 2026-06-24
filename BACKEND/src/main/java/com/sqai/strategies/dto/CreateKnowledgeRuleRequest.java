package com.sqai.strategies.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class CreateKnowledgeRuleRequest {

    @NotNull(message = "orgId es requerido")
    private Long orgId;

    private Long clientId;
    private Long productId;
    private Long moduleId;
    private String industry;

    @Size(max = 255)
    private String title;

    @NotBlank(message = "content es requerido")
    @Size(min = 30, max = 10000, message = "content debe tener entre 30 y 10000 caracteres")
    private String content;

    @NotNull(message = "createdBy es requerido")
    private Long createdBy;

    public Long getOrgId() { return orgId; }
    public void setOrgId(Long orgId) { this.orgId = orgId; }

    public Long getClientId() { return clientId; }
    public void setClientId(Long clientId) { this.clientId = clientId; }

    public Long getProductId() { return productId; }
    public void setProductId(Long productId) { this.productId = productId; }

    public Long getModuleId() { return moduleId; }
    public void setModuleId(Long moduleId) { this.moduleId = moduleId; }

    public String getIndustry() { return industry; }
    public void setIndustry(String industry) { this.industry = industry; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }

    public Long getCreatedBy() { return createdBy; }
    public void setCreatedBy(Long createdBy) { this.createdBy = createdBy; }
}
