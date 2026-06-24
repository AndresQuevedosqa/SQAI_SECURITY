package com.sqai.strategies.dto;

import java.time.LocalDateTime;
import java.util.List;

public class StrategyV2Request {
    private String projectName;
    private String metodologia;
    private Integer sprintDuracion;
    private String documentoMarkdown;
    private List<String> riesgos;
    // Otros campos v2 relevantes

    // Getters y setters
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public String getMetodologia() { return metodologia; }
    public void setMetodologia(String metodologia) { this.metodologia = metodologia; }
    public Integer getSprintDuracion() { return sprintDuracion; }
    public void setSprintDuracion(Integer sprintDuracion) { this.sprintDuracion = sprintDuracion; }
    public String getDocumentoMarkdown() { return documentoMarkdown; }
    public void setDocumentoMarkdown(String documentoMarkdown) { this.documentoMarkdown = documentoMarkdown; }
    public List<String> getRiesgos() { return riesgos; }
    public void setRiesgos(List<String> riesgos) { this.riesgos = riesgos; }
}
