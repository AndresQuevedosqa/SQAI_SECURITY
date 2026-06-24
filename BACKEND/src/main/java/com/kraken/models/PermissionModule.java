/**
 * Enumeración que representa los módulos de permisos dentro del sistema.
 * Cada valor incluye un <i>displayName</i> legible en español, que puede ser utilizado en interfaces de usuario, reportes o auditorías.
 */
package com.kraken.models;

public enum PermissionModule {
    TEST_CASES("Casos de Prueba"),
    EXECUTIONS("Ejecuciones"),
    REPORTS("Reportes"),
    CONFIGURATION("Configuración"),
    USERS("Usuarios"),
    SYSTEM("Sistema");

    private final String displayName;

    PermissionModule(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}