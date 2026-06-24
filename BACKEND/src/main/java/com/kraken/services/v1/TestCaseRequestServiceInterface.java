package com.kraken.services.v1;

import com.kraken.dto.requests.v1.TestCaseRequestRequestDTO;
import com.kraken.dto.responses.v1.TestCaseRequestResponseDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión de solicitudes de casos de prueba
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar las operaciones CRUD sobre las solicitudes de casos de prueba.
 */

public interface TestCaseRequestServiceInterface {
    List<TestCaseRequestResponseDTO> getAll();
    TestCaseRequestResponseDTO getById(Long id);
    TestCaseRequestResponseDTO create(TestCaseRequestRequestDTO request);
    TestCaseRequestResponseDTO update(Long id, TestCaseRequestRequestDTO request);
    void delete(Long id);
    TestCaseRequestResponseDTO finalizeReviewByTestAutomationId(String testAutomationId);
}

