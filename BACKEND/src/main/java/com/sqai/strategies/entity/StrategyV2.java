package com.sqai.strategies.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.List;

@Entity
@Table(name = "strategy_v2")
public class StrategyV2 {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String projectName;

    @Column(nullable = false)
    private String metodologia;

    @Column(nullable = false)
    private Integer sprintDuracion;

    @Column(nullable = false)
    private LocalDateTime fechaCreacion;

    @Column(columnDefinition = "TEXT")
    private String documentoMarkdown;

    // Ejemplo de campos anidados: lista de riesgos
    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "strategy_v2_risks", joinColumns = @JoinColumn(name = "strategy_v2_id"))
    private List<String> riesgos;

    // Otros campos v2 relevantes pueden agregarse aquí

    // Getters y setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getProjectName() { return projectName; }
    public void setProjectName(String projectName) { this.projectName = projectName; }
    public String getMetodologia() { return metodologia; }
    public void setMetodologia(String metodologia) { this.metodologia = metodologia; }
    public Integer getSprintDuracion() { return sprintDuracion; }
    public void setSprintDuracion(Integer sprintDuracion) { this.sprintDuracion = sprintDuracion; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(LocalDateTime fechaCreacion) { this.fechaCreacion = fechaCreacion; }
    public String getDocumentoMarkdown() { return documentoMarkdown; }
    public void setDocumentoMarkdown(String documentoMarkdown) { this.documentoMarkdown = documentoMarkdown; }
    public List<String> getRiesgos() { return riesgos; }
    public void setRiesgos(List<String> riesgos) { this.riesgos = riesgos; }
}
