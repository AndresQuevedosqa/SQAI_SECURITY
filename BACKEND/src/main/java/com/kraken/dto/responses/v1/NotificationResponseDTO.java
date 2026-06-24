package com.kraken.dto.responses.v1;

import com.kraken.models.Notification.NotificationType;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * DTO de respuesta que representa una notificación dentro del sistema.
 * Se utiliza en operaciones de consulta para devolver información detallada sobre las notificaciones enviadas a los usuarios, incluyendo su estado de lectura,
 * tipo, contenido y trazabilidad temporal.
 */
@Data
public class NotificationResponseDTO {

    private String id;
    private String userId;
    private String title;
    private String message;
    private String executionStatus;
    private boolean isRead;
    private NotificationType notificationType;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}