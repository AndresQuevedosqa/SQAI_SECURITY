package com.kraken.enums;

/**
 * FEAT-06 Sprint 1, B-03: Tipos de módulo origen de casos de prueba.
 * 
 * Únicamente TEST_GENERATOR es exportable a Jira/Azure DevOps.
 * KRAKEN (scripts de automatización) no son exportables (RN-13, PC-E-08).
 */
public enum ModuleType {
    
    TEST_GENERATOR("TEST_GENERATOR", "Generador de Casos de Prueba (exportable)"),
    KRAKEN("KRAKEN", "Automatización Kraken (no exportable)");
    
    private final String code;
    private final String description;
    
    ModuleType(String code, String description) {
        this.code = code;
        this.description = description;
    }
    
    public String getCode() {
        return code;
    }
    
    public String getDescription() {
        return description;
    }
    
    /**
     * Determina si el módulo es exportable.
     * @return true si es TEST_GENERATOR, false para otros módulos.
     */
    public boolean isExportable() {
        return this == TEST_GENERATOR;
    }
}
