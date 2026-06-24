package com.kraken.services.v1;

import com.kraken.dto.requests.v1.PromptRequestDTO;
import com.kraken.dto.responses.v1.PromptResponseDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión de prompts
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar las operaciones de negocio relacionadas con los prompts creados por los usuarios.
 * Esta interfaz asegura consistencia en la definición de operaciones sobre prompts,
 */

public interface PromptServiceInterface {
    List<PromptResponseDTO> getAll(String name, String createdBy, java.time.LocalDate createdDate);
    PromptResponseDTO getById(Long id);
    PromptResponseDTO create(PromptRequestDTO request);
    PromptResponseDTO update(Long id, PromptRequestDTO request);
    void delete(Long id);
    PromptResponseDTO approve(Long id);
    PromptResponseDTO disapprove(Long id);
}
