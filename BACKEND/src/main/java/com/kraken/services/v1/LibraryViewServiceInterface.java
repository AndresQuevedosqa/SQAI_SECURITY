package com.kraken.services.v1;

import com.kraken.dto.requests.v1.LibraryViewRequestDTO;
import com.kraken.dto.responses.v1.LibraryViewResponseDTO;
import java.util.List;
/**
 * Interfaz de servicio para la gestión de vistas de librería.
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar
 * las operaciones de negocio relacionadas con las vistas de librería.
 */

public interface LibraryViewServiceInterface {
    LibraryViewResponseDTO createView(LibraryViewRequestDTO viewDTO);
    LibraryViewResponseDTO getViewById(String id);
    List<LibraryViewResponseDTO> getAllViews();
    LibraryViewResponseDTO updateView(String id, LibraryViewRequestDTO viewDTO);
    void deleteView(String id);
}