package com.performance.scriptsPerformance.validator;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

/**
 * Clase que encapsula los resultados de validación de scripts.
 * Diferencia entre errores (bloquean la operación) y advertencias (no bloquean).
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class ValidationResult {

    @Builder.Default
    private List<String> errors = new ArrayList<>();

    @Builder.Default
    private List<String> warnings = new ArrayList<>();

    /**
     * Indica si la validación pasó (sin errores).
     * Las advertencias no afectan el resultado.
     */
    public boolean isValid() {
        return errors.isEmpty();
    }

    /**
     * Indica si hay advertencias.
     */
    public boolean hasWarnings() {
        return !warnings.isEmpty();
    }

    /**
     * Agrega un error.
     */
    public void addError(String message) {
        this.errors.add(message);
    }

    /**
     * Agrega una advertencia.
     */
    public void addWarning(String message) {
        this.warnings.add(message);
    }

    /**
     * Agrega múltiples errores.
     */
    public void addErrors(List<String> messages) {
        this.errors.addAll(messages);
    }

    /**
     * Agrega múltiples advertencias.
     */
    public void addWarnings(List<String> messages) {
        this.warnings.addAll(messages);
    }

    /**
     * Combina otro resultado de validación.
     */
    public void merge(ValidationResult other) {
        if (other != null) {
            this.errors.addAll(other.getErrors());
            this.warnings.addAll(other.getWarnings());
        }
    }

    /**
     * Retorna un resumen legible de errores y advertencias.
     */
    public String getSummary() {
        StringBuilder sb = new StringBuilder();
        if (!errors.isEmpty()) {
            sb.append("Errores (").append(errors.size()).append("):\n");
            errors.forEach(e -> sb.append("  - ").append(e).append("\n"));
        }
        if (!warnings.isEmpty()) {
            sb.append("Advertencias (").append(warnings.size()).append("):\n");
            warnings.forEach(w -> sb.append("  - ").append(w).append("\n"));
        }
        return sb.length() == 0 ? "Validación exitosa" : sb.toString();
    }
}
