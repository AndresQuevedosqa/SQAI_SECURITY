package com.sqai.strategies.dto;

import java.time.Instant;
import java.util.List;

public class N8NPayload {

    /** Contexto jerárquico requerido por N8N (§5.6 contrato de request). */
    public static class N8NContext {
        private String orgId;
        private String clientId;
        private String productId;
        private String moduleId;

        public N8NContext() {}
        public N8NContext(String orgId, String clientId, String productId, String moduleId) {
            this.orgId = orgId;
            this.clientId = clientId;
            this.productId = productId;
            this.moduleId = moduleId;
        }
        public String getOrgId() { return orgId; }
        public void setOrgId(String orgId) { this.orgId = orgId; }
        public String getClientId() { return clientId; }
        public void setClientId(String clientId) { this.clientId = clientId; }
        public String getProductId() { return productId; }
        public void setProductId(String productId) { this.productId = productId; }
        public String getModuleId() { return moduleId; }
        public void setModuleId(String moduleId) { this.moduleId = moduleId; }
    }

    /** Documento de entrada normalizado (§5.6 contrato de request). */
    public static class DocumentItem {
        private String fileName;
        private String extension;
        private String detectedFormat;
        private String normalizedContent;

        public DocumentItem() {}
        public DocumentItem(String fileName, String extension, String detectedFormat, String normalizedContent) {
            this.fileName = fileName;
            this.extension = extension;
            this.detectedFormat = detectedFormat;
            this.normalizedContent = normalizedContent;
        }
        public String getFileName() { return fileName; }
        public void setFileName(String fileName) { this.fileName = fileName; }
        public String getExtension() { return extension; }
        public void setExtension(String extension) { this.extension = extension; }
        public String getDetectedFormat() { return detectedFormat; }
        public void setDetectedFormat(String detectedFormat) { this.detectedFormat = detectedFormat; }
        public String getNormalizedContent() { return normalizedContent; }
        public void setNormalizedContent(String normalizedContent) { this.normalizedContent = normalizedContent; }
    }

    /** Regla de negocio activa del org enviada para evaluación explícita por N8N. */
    public static class BusinessRuleItem {
        private Long ruleId;
        private String title;
        private String ruleText;

        public BusinessRuleItem() {}
        public BusinessRuleItem(Long ruleId, String title, String ruleText) {
            this.ruleId = ruleId;
            this.title = title;
            this.ruleText = ruleText;
        }
        public Long getRuleId() { return ruleId; }
        public void setRuleId(Long ruleId) { this.ruleId = ruleId; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getRuleText() { return ruleText; }
        public void setRuleText(String ruleText) { this.ruleText = ruleText; }
    }

    /** Chunk de conocimiento con todos los campos requeridos por §5.6 contrato. */
    public static class KnowledgeChunkItem {
        private String chunkId;
        private String sourceType;
        private Integer specificityLevel;
        private String sourceSummary;
        private String content;
        private String status;

        public KnowledgeChunkItem() {}
        public KnowledgeChunkItem(String chunkId, String sourceType, Integer specificityLevel,
                                  String sourceSummary, String content, String status) {
            this.chunkId = chunkId;
            this.sourceType = sourceType;
            this.specificityLevel = specificityLevel;
            this.sourceSummary = sourceSummary;
            this.content = content;
            this.status = status;
        }
        public String getChunkId() { return chunkId; }
        public void setChunkId(String chunkId) { this.chunkId = chunkId; }
        public String getSourceType() { return sourceType; }
        public void setSourceType(String sourceType) { this.sourceType = sourceType; }
        public Integer getSpecificityLevel() { return specificityLevel; }
        public void setSpecificityLevel(Integer specificityLevel) { this.specificityLevel = specificityLevel; }
        public String getSourceSummary() { return sourceSummary; }
        public void setSourceSummary(String sourceSummary) { this.sourceSummary = sourceSummary; }
        public String getContent() { return content; }
        public void setContent(String content) { this.content = content; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
    }

    private Long analysisId;
    private String requestedAt;
    private N8NContext context;
    private List<DocumentItem> documents;
    private List<KnowledgeChunkItem> knowledgeChunks;
    private List<BusinessRuleItem> businessRules;
    private List<String> existingCaseTitles;
    private boolean hasKnowledgeInconsistency;
    /** Idioma de respuesta esperado por el modelo. Siempre "es" para garantizar español. */
    private String language = "es";
    /** Temperatura del modelo: 0.1 garantiza alta repetibilidad ante el mismo input. */
    private Double temperature = 0.1;

    public N8NPayload() {}

    public N8NPayload(Long analysisId, Long orgId, Long clientId, Long productId, Long moduleId,
                      String analysisContext, List<DocumentItem> documents) {
        this.analysisId = analysisId;
        this.requestedAt = Instant.now().toString();
        this.context = new N8NContext(
            orgId     != null ? orgId.toString()     : "0",
            clientId  != null ? clientId.toString()  : "0",
            productId != null ? productId.toString() : "0",
            moduleId  != null ? moduleId.toString()  : null
        );
        this.documents = documents;
    }

    public Long getAnalysisId() { return analysisId; }
    public void setAnalysisId(Long analysisId) { this.analysisId = analysisId; }

    public String getRequestedAt() { return requestedAt; }
    public void setRequestedAt(String requestedAt) { this.requestedAt = requestedAt; }

    public N8NContext getContext() { return context; }
    public void setContext(N8NContext context) { this.context = context; }

    public List<DocumentItem> getDocuments() { return documents; }
    public void setDocuments(List<DocumentItem> documents) { this.documents = documents; }

    public List<KnowledgeChunkItem> getKnowledgeChunks() { return knowledgeChunks; }
    public void setKnowledgeChunks(List<KnowledgeChunkItem> knowledgeChunks) { this.knowledgeChunks = knowledgeChunks; }

    public List<BusinessRuleItem> getBusinessRules() { return businessRules; }
    public void setBusinessRules(List<BusinessRuleItem> businessRules) { this.businessRules = businessRules; }

    public List<String> getExistingCaseTitles() { return existingCaseTitles; }
    public void setExistingCaseTitles(List<String> existingCaseTitles) { this.existingCaseTitles = existingCaseTitles; }

    public boolean isHasKnowledgeInconsistency() { return hasKnowledgeInconsistency; }
    public void setHasKnowledgeInconsistency(boolean hasKnowledgeInconsistency) {
        this.hasKnowledgeInconsistency = hasKnowledgeInconsistency;
    }

    public String getLanguage() { return language; }
    public void setLanguage(String language) { this.language = language; }

    public Double getTemperature() { return temperature; }
    public void setTemperature(Double temperature) { this.temperature = temperature; }
}
