package com.kraken.services.v1;

import com.kraken.dto.requests.v1.TestTypeRequestDTO;
import com.kraken.dto.responses.v1.TestTypeResponseDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión de tipos de prueba
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar las operaciones CRUD sobre los tipos de prueba en el sistema.
 */

public interface TestTypeServiceInterface {
    List<TestTypeResponseDTO> getAll();
    TestTypeResponseDTO getById(Long id);
    TestTypeResponseDTO create(TestTypeRequestDTO request);
    TestTypeResponseDTO update(Long id, TestTypeRequestDTO request);
    void delete(Long id);

    // Métodos para compatibilidad con testAutomationId (String)
    TestTypeResponseDTO getByTestAutomationId(String testAutomationId);
    TestTypeResponseDTO updateByTestAutomationId(String testAutomationId, TestTypeRequestDTO request);
    void deleteByTestAutomationId(String testAutomationId);
}
