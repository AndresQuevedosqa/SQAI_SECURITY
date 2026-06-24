/**
 * DTO de respuesta que representa un objeto dentro de una librería del sistema.
 * Da operaciones de consulta para devolver información detallada sobre objetos almacenados en librerías del sistema, incluyendo su tipo, valor y
 * asociaciones con vistas y aplicaciones.
 */
package com.kraken.dto.responses.v1;

public record LibraryObjectResponseDTO(
    String id,
    String name,
    String type,
    String value,
    String libraryViewId,
    String libraryApplicationId
) {

        public static LibraryObjectResponseDTO of(Object id2, String name2, String type2, String value2, String viewId2,
                String appId) {
            return new LibraryObjectResponseDTO(id2 != null ? String.valueOf(id2) : null, name2, type2, value2, viewId2, appId);
        }
    }

