package com.kraken.services.v1;

import com.kraken.dto.requests.v1.AiIntegrationRequestDTO;
import com.kraken.dto.responses.v1.AiIntegrationResponseDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión de integraciones de Inteligencia Artificial.
 * Esta interfaz asegura consistencia en la definición de operaciones sobre integraciones de AI, separando el contrato de la implementación y facilitando la extensibilidad y el mantenimiento
 * del sistema.
 */

public interface AiIntegrationServiceInterface {
    List<AiIntegrationResponseDTO> getAll();
    AiIntegrationResponseDTO getById(Long id);
    AiIntegrationResponseDTO create(AiIntegrationRequestDTO request);
    AiIntegrationResponseDTO update(Long id, AiIntegrationRequestDTO request);
    void delete(Long id);
}

