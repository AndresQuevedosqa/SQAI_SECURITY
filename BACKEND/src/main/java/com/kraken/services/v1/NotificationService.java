package com.kraken.services.v1;

import com.kraken.dto.requests.v1.NotificationRequestDTO;
import com.kraken.dto.responses.v1.NotificationResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.Notification;
import com.kraken.models.User;
import com.kraken.repositories.NotificationRepository;
import com.kraken.dto.requests.v1.TestExecutionNotificationRequestDTO;
import com.kraken.models.Notification.ExecutionStatus;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;
/**
 * Servicio para la gestión de notificaciones.

 * Implementa la interfaz y proporciona operaciones de negocio sobre las notificaciones de usuarios, incluyendo creación, consulta, actualización
 * de estado y eliminación lógica.
 */

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService implements NotificationServiceInterface {

    private final NotificationRepository notificationRepository;
    private final ModelMapper modelMapper;
    private final SecurityUtils securityUtils;

    @Override
    @Transactional
    public NotificationResponseDTO create(NotificationRequestDTO request) {
        Notification notification = modelMapper.map(request, Notification.class);
        Notification saved = notificationRepository.save(notification);
        return modelMapper.map(saved, NotificationResponseDTO.class);
    }

    @Override
    @Transactional
    public NotificationResponseDTO createTestExecutionNotification(TestExecutionNotificationRequestDTO request) {
        Notification notification = Notification.builder()
            .userId(securityUtils.getCurrentAuthenticatedUser().getId())
            .title("Ejecución de prueba: " + request.getTestAutomationId())
            .message(request.getMessage())
            .notificationType(Notification.NotificationType.TEST_EXECUTION)
            .testExecutionId(request.getExecutionId())
            .testAutomationId(request.getTestAutomationId())
            .executionStatus(request.getExecutionStatus()) // Asegurar que se asigna
            .build();
            
        Notification saved = notificationRepository.save(notification);
        return modelMapper.map(saved, NotificationResponseDTO.class);
    }

    private String getExecutionTitle(ExecutionStatus status) {
        return switch (status) {
            case IN_PROGRESS -> "Ejecución de prueba iniciada";
            case COMPLETED -> "Ejecución de prueba completada";
            case FAILED -> "Ejecución de prueba fallida";
            default -> "Actualización de ejecución de prueba";
        };
    }

    private String getExecutionMessage(String testAutomationId, ExecutionStatus status, String additionalMessage) {
        String baseMessage = "Caso de prueba " + testAutomationId + ": ";
        String statusMessage = switch (status) {
            case IN_PROGRESS -> "en proceso de ejecución";
            case COMPLETED -> "completado exitosamente";
            case FAILED -> "falló durante la ejecución";
            default -> "actualizado su estado";
        };
        
        if (additionalMessage != null && !additionalMessage.isBlank()) {
            return baseMessage + statusMessage + ". " + additionalMessage;
        }
        return baseMessage + statusMessage;
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationResponseDTO> getByTestExecutionId(String testExecutionId) {
        return notificationRepository.findByTestExecutionIdAndDeletedAtIsNull(testExecutionId).stream()
                .map(notification -> modelMapper.map(notification, NotificationResponseDTO.class))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationResponseDTO getById(String id) {
        Notification notification = notificationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + id));
        return modelMapper.map(notification, NotificationResponseDTO.class);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationResponseDTO> getAllForCurrentUser() {
        User user = securityUtils.getCurrentAuthenticatedUser();
        List<Notification> notifications = notificationRepository.findByUserIdAndDeletedAtIsNull(user.getId());
        if (notifications == null) {
            return List.of();
        }
        return notifications.stream()
                .map(notification -> modelMapper.map(notification, NotificationResponseDTO.class))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationResponseDTO> getUnreadForCurrentUser() {
        User user = securityUtils.getCurrentAuthenticatedUser();
        return notificationRepository.findByUserIdAndIsReadAndDeletedAtIsNull(user.getId(), false).stream()
                .map(notification -> modelMapper.map(notification, NotificationResponseDTO.class))
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public void markAsRead(String id) {
        Notification notification = notificationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + id));
        notification.setIsRead(true);
        notificationRepository.save(notification);
    }

    @Override
    @Transactional
    public void markAllAsRead() {
        User user = securityUtils.getCurrentAuthenticatedUser();
        notificationRepository.markAllAsRead(user.getId());
    }

    @Override
    @Transactional
    public void delete(String id) {
        Notification notification = notificationRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found with id: " + id));
        notificationRepository.softDelete(id);
    }

    @Override
    @Transactional
    public void createExpirationNotification(String userId, String testCaseId) {
        log.info("[NotificationService] Creando notificación de expiración para usuario {} caso {}",
                userId, testCaseId);
        Notification notification = Notification.builder()
                .userId(userId)
                .title("Caso de prueba eliminado automáticamente")
                .message("Tu caso de prueba recomendado no fue validado dentro del plazo establecido y ha sido eliminado automáticamente.")
                .notificationType(Notification.NotificationType.SYSTEM)
                .isRead(false)
                .build();
        notificationRepository.save(notification);
        log.info("[NotificationService] Notificación de expiración guardada para usuario {} caso {}",
                userId, testCaseId);
    }
}
