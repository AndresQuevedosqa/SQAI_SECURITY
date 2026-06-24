package com.kraken.services.v1;

import com.kraken.dto.requests.v1.NotificationRequestDTO;
import com.kraken.dto.requests.v1.TestExecutionNotificationRequestDTO;
import com.kraken.dto.responses.v1.NotificationResponseDTO;

import java.util.List;
/**
 * Interfaz de servicio para la gestión de notificaciones
 * Define el contrato que debe implementar cualquier clase de servicio encargada de manejar las operaciones de negocio relacionadas con las notificaciones de usuarios, incluyendo
 * creación, consulta, actualización de estado y eliminación lógica.
 */

public interface NotificationServiceInterface {
    NotificationResponseDTO create(NotificationRequestDTO request);
    NotificationResponseDTO getById(String id);
    List<NotificationResponseDTO> getAllForCurrentUser();
    List<NotificationResponseDTO> getUnreadForCurrentUser();
    void markAsRead(String id);
    void markAllAsRead();
    void delete(String id);

    NotificationResponseDTO createTestExecutionNotification(TestExecutionNotificationRequestDTO request);
    List<NotificationResponseDTO> getByTestExecutionId(String testExecutionId);
    void createExpirationNotification(String userId, String testCaseId);
}