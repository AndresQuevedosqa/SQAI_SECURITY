package com.kraken.services.v1;

import com.kraken.dto.requests.v1.TestCaseDiscardRequestDTO;
import com.kraken.dto.responses.v1.TestCaseDiscardResponseDTO;
import com.kraken.models.TestCaseDiscardHistory;

import java.util.List;

/**
 * Interfaz de servicio para la gestión del historial de descarte de casos de prueba.
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar
 * las operaciones relacionadas con el registro y consulta del historial de descartes.
 * 
 * Esta interfaz asegura consistencia en la definición de operaciones sobre el historial de descartes,
 * separando el contrato de la implementación y facilitando la extensibilidad y el mantenimiento del sistema.
 */
public interface TestDiscardHistoryServiceInterface {
    
    /**
     * Registrar un descarte de caso de prueba.
     * @param testCaseId ID del caso de prueba descartado
     * @param user Usuario que realizó el descarte
     * @param motivo Motivo del descarte
     * @param orgId ID de la organización (UUID)
     */
    void registrarDescarte(String testCaseId, String user, String motivo, String orgId);
    
    /**
     * Guardar la acción de un líder sobre un caso descartado.
     * @param testCaseId ID del caso de prueba
     * @param leader Líder que realizó la acción
     * @param action Acción realizada (APPROVED/DISCARDED)
     * @param comments Comentarios del líder
     * @param orgId ID de la organización (UUID)
     */
    void saveLeaderAction(String testCaseId, String leader, String action, String comments, String orgId);
    
    /**
     * Obtener el historial de descartes de una organización.
     * @param orgId ID de la organización (UUID)
     * @return Lista de registros del historial
     */
    List<TestCaseDiscardHistory> obtenerHistorial(String orgId);
    
    /**
     * Obtener el historial de descartes visible (últimos 7 días).
     * @return Lista de registros visibles
     */
    List<TestCaseDiscardHistory> obtenerHistoriaVisible();
    
    /**
     * Obtener casos próximos a expirar (en los próximos 5 días).
     * @return Lista de casos próximos a expirar
     */
    List<TestCaseDiscardHistory> getNextToExpire();
    
    /**
     * Crear un nuevo registro de descarte de caso de prueba.
     * El usuario que descartó será el usuario autenticado actualmente en el sistema.
     * @param requestDTO Datos del descarte a registrar
     * @return DTO con la información del registro creado
     */
    TestCaseDiscardResponseDTO createDiscardHistory(TestCaseDiscardRequestDTO requestDTO);
}
