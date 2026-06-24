package com.kraken.services.v1;

import com.kraken.dto.requests.v1.TestAutomationExecutionRequestDTO;
import com.kraken.dto.responses.v1.TestAutomationExecutionResponseDTO;
import org.springframework.data.domain.Page;

import java.time.LocalDate;
import java.util.List;
/**
 * Interfaz de servicio para la gestión de ejecuciones de pruebas automatizadas
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar las operaciones de negocio relacionadas con ejecuciones de pruebas, incluyendo creación,
 * actualización, consulta y eliminación.
 */

public interface TestAutomationExecutionServiceInterface {
    List<TestAutomationExecutionResponseDTO> getAllExecutions(int limitResult);
    Page<TestAutomationExecutionResponseDTO> getAllExecutionsPaginated(int page, int size);
    Page<TestAutomationExecutionResponseDTO> getExecutionHistory(int page,
                                                                 int size,
                                                                 LocalDate fromDate,
                                                                 LocalDate toDate,
                                                                 String userFilter,
                                                                 String scriptFilter);
    TestAutomationExecutionResponseDTO createExecution(TestAutomationExecutionRequestDTO request);
    TestAutomationExecutionResponseDTO getExecutionById(String id);
    List<TestAutomationExecutionResponseDTO> getExecutionsByTestAutomation(String testAutomationId);
    TestAutomationExecutionResponseDTO updateExecution(String id, TestAutomationExecutionRequestDTO request);
    void deleteExecution(String id);
    TestAutomationExecutionResponseDTO updateTestExecution(String id, String status, String logs, String report);
}
