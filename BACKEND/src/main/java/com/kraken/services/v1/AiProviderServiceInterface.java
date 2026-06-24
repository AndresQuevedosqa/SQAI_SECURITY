package com.kraken.services.v1;

import com.kraken.dto.requests.v1.AiProviderRequestDTO;
import com.kraken.dto.responses.v1.AiProviderResponseDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión de proveedores de Inteligencia Artificial ({@link com.kraken.models.AiProvider}).
 * Esta interfaz asegura consistencia en la definición de operaciones sobre proveedores de AI,
 */

public interface AiProviderServiceInterface {
    List<AiProviderResponseDTO> getAll();
    AiProviderResponseDTO getById(Long id);
    AiProviderResponseDTO create(AiProviderRequestDTO request);
    AiProviderResponseDTO update(Long id, AiProviderRequestDTO request);
    void delete(Long id);
}

