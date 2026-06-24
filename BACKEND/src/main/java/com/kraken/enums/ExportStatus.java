package com.kraken.enums;

/**
 * FEAT-06 Sprint 3, B-10: Estados de una exportación de caso de prueba.
 * 
 * Utilizado en tabla test_case_exports (a crear en B-02).
 * Indica el resultado final de intentar exportar un caso a Jira o Azure DevOps.
 */
public enum ExportStatus {
    
    PENDING("PENDING", "Exportación pendiente (aún no se inicia)"),
    EXPORTING("EXPORTING", "En progreso"),
    EXPORTED("EXPORTED", "Exportación exitosa — caso bloqueado en SQAi"),
    EXPORT_ERROR("EXPORT_ERROR", "Fallo temporal (reintentable)"),
    EXPORT_FAILED_AUTH("EXPORT_FAILED_AUTH", "Fallo de autenticación — notificación al Admin"),
    EXPORT_FAILED_PERMANENT("EXPORT_FAILED_PERMANENT", "Error no recuperable (ej: proyecto no existe)"),
    RETRY_PENDING("RETRY_PENDING", "En cola para reintento después de fallo"),
    RETRIED("RETRIED", "Reintentado tras fallo anterior");
    
    private final String code;
    private final String description;
    
    ExportStatus(String code, String description) {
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
     * Determina si el estado es terminal (no cambiará más).
     */
    public boolean isTerminal() {
        return this == EXPORTED || this == EXPORT_FAILED_PERMANENT || this == EXPORT_FAILED_AUTH;
    }
    
    /**
     * Determina si la exportación fue exitosa.
     */
    public boolean isSuccess() {
        return this == EXPORTED;
    }
}
