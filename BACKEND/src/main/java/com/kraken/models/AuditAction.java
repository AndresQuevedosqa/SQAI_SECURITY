/**
 * Enumeración que representa las acciones de auditoría relacionadas con la verificación de permisos.
 * Cada valor incluye una descripción legible que puede ser utilizada para propósitos de auditoría, logging o trazabilidad.
 */

package com.kraken.models;

public enum AuditAction {
    GRANTED("Permission granted"),
    DENIED("Permission denied"),
    CHECKED("Permission checked");

    private final String description;

    AuditAction(String description) {
        this.description = description;
    }

    public String getDescription() {
        return description;
    }
}