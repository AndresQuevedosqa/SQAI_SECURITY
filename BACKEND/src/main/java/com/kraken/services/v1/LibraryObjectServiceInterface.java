package com.kraken.services.v1;

import com.kraken.dto.requests.v1.LibraryObjectRequestDTO;
import com.kraken.dto.responses.v1.LibraryObjectResponseDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión de objetos de librería .
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar operaciones de negocio relacionadas con los objetos de librería.
 */

public interface LibraryObjectServiceInterface {
    List<LibraryObjectResponseDTO> getAllObjects(String viewId);
    LibraryObjectResponseDTO getObjectById(String id);
    LibraryObjectResponseDTO createObject(LibraryObjectRequestDTO objectDTO);
    LibraryObjectResponseDTO updateObject(String id, LibraryObjectRequestDTO objectDTO);
    void deleteObject(String id);
}