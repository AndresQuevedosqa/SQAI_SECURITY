package com.kraken.services.v1;

import com.kraken.dto.requests.v1.TestStandardTransversalRequestDTO;
import com.kraken.dto.responses.v1.TestStandardTransversalResponseDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión de estándares transversales de prueba
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar pruebas en el sistema.
 */

public interface TestStandardTransversalServiceInterface {
    List<TestStandardTransversalResponseDTO> getAll();
    TestStandardTransversalResponseDTO getById(Long id);
    TestStandardTransversalResponseDTO create(TestStandardTransversalRequestDTO request);
    TestStandardTransversalResponseDTO update(Long id, TestStandardTransversalRequestDTO request);
    void delete(Long id);

    // Métodos para compatibilidad con testAutomationId (String)
    TestStandardTransversalResponseDTO getByTestAutomationId(String testAutomationId);
    TestStandardTransversalResponseDTO updateByTestAutomationId(String testAutomationId, TestStandardTransversalRequestDTO request);
    void deleteByTestAutomationId(String testAutomationId);
}
