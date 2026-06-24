package com.kraken.dto.requests.v1;

import com.kraken.models.Notification.ExecutionStatus;
import com.kraken.models.Notification.NotificationType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * DTO de solicitud para la creación y envío de notificaciones dentro del sistema.
 * Se utiliza en operaciones de creación y envío de notificaciones a usuarios,
 */
@Data
public class NotificationRequestDTO {

    @NotBlank(message = "User ID is required")
    @Size(min = 36, max = 36, message = "User ID must be 36 characters")
    private String userId;

    @NotBlank(message = "Title is required")
    @Size(max = 255, message = "Title must be less than 255 characters")
    private String title;

    @NotBlank(message = "Message is required")
    private String message;

    @NotNull(message = "Notification type is required")
    private NotificationType notificationType;

    private String testExecutionId;
    private String testAutomationId;
    private ExecutionStatus executionStatus;
}
