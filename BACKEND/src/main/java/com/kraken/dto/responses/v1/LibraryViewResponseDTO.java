/**
 * DTO de respuesta que representa la información de una vista de librería dentro del sistema.
 * utiliza en operaciones de consulta para devolver información detallada sobre las vistas de librería registradas en el sistema, facilitando la integración
 * entre entidades de dominio y respuestas de API.
 */
package com.kraken.dto.responses.v1;

import com.kraken.models.LibraryView;
// import java.time.LocalDateTime;

public record LibraryViewResponseDTO(
    String id,
    String name,
    String libraryApplicationId
) {
    public static LibraryViewResponseDTO fromEntity(LibraryView view) {
        return new LibraryViewResponseDTO(
            view.getId(),
            view.getName(),
            view.getLibraryApplication() != null ? 
                view.getLibraryApplication().getId() : null
        );
    }
}