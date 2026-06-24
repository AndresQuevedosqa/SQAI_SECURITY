package com.kraken.services.v1;

import com.kraken.dto.requests.v1.ExternalTokenRequestDTO;
import com.kraken.dto.responses.v1.ExternalTokenResponseDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión de tokens externos .
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar las operaciones de negocio relacionadas con los tokens externos, que permiten la integración
 * con servicios externos mediante credenciales y tokens de acceso.
 */

public interface ExternalTokenServiceInterface {
    List<ExternalTokenResponseDTO> getAll();
    ExternalTokenResponseDTO getById(Long id);
    ExternalTokenResponseDTO create(ExternalTokenRequestDTO request);
    ExternalTokenResponseDTO update(Long id, ExternalTokenRequestDTO request);
    void delete(Long id);
}

