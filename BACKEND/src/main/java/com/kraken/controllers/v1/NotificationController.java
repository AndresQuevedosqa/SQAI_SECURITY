package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.NotificationRequestDTO;
import com.kraken.dto.requests.v1.TestExecutionNotificationRequestDTO;
import com.kraken.dto.responses.v1.NotificationResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.NotificationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import java.net.URI;
import java.util.List;

/**
 * Controlador REST para la gestión de notificaciones de usuario.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Crear una notificación asociada a la ejecución de pruebas.</li>
 *   <li>Obtener todas las notificaciones vinculadas a un ID de ejecución de pruebas.</li>
 *   <li>Crear una nueva notificación genérica y devolver su ubicación.</li>
 *   <li>Consultar una notificación específica por su ID.</li>
 *   <li>Listar todas las notificaciones del usuario actual.</li>
 *   <li>Listar las notificaciones no leídas del usuario actual.</li>
 *   <li>Marcar una notificación como leída.</li>
 *   <li>Marcar todas las notificaciones como leídas.</li>
 *   <li>Eliminar una notificación por su ID.</li>
 * </ul>
 */

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService notificationService;

    @PostMapping("/test-execution")
    @RequirePermission(Permission.NOTIFICATION_CREATE)
    public ResponseEntity<NotificationResponseDTO> createTestExecutionNotification(
            @Valid @RequestBody TestExecutionNotificationRequestDTO request) {
        NotificationResponseDTO response = notificationService.createTestExecutionNotification(request);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/test-execution/{testExecutionId}")
    @RequirePermission(Permission.NOTIFICATION_INDEX)
    public ResponseEntity<List<NotificationResponseDTO>> getByTestExecutionId(
            @PathVariable String testExecutionId) {
        return ResponseEntity.ok(notificationService.getByTestExecutionId(testExecutionId));
    }

    @PostMapping
    @RequirePermission(Permission.NOTIFICATION_CREATE)
    public ResponseEntity<NotificationResponseDTO> create(@Valid @RequestBody NotificationRequestDTO request) {
        NotificationResponseDTO response = notificationService.create(request);
        URI location = ServletUriComponentsBuilder
                .fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(response.getId())
                .toUri();
        return ResponseEntity.created(location).body(response);
    }

    @GetMapping("/{id}")
    @RequirePermission(Permission.NOTIFICATION_VIEW)
    public ResponseEntity<NotificationResponseDTO> getById(@PathVariable String id) {
        return ResponseEntity.ok(notificationService.getById(id));
    }

    @GetMapping
    @RequirePermission(Permission.NOTIFICATION_VIEW)
    public ResponseEntity<List<NotificationResponseDTO>> getAllForCurrentUser() {
        return ResponseEntity.ok(notificationService.getAllForCurrentUser());
    }

    @GetMapping("/unread")
     @RequirePermission(Permission.NOTIFICATION_MARK_UNREAD)   
    public ResponseEntity<List<NotificationResponseDTO>> getUnreadForCurrentUser() {
        return ResponseEntity.ok(notificationService.getUnreadForCurrentUser());
    }

    @PatchMapping("/{id}/read")
    @RequirePermission(Permission.NOTIFICATION_MARK_READ)
    public ResponseEntity<Void> markAsRead(@PathVariable String id) {
        notificationService.markAsRead(id);
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/read-all")
    @RequirePermission(Permission.NOTIFICATION_MARK_ALL_READ)
    public ResponseEntity<Void> markAllAsRead() {
        notificationService.markAllAsRead();
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/{id}")
    @RequirePermission(Permission.NOTIFICATION_DELETE)
    public ResponseEntity<Void> delete(@PathVariable String id) {
        notificationService.delete(id);
        return ResponseEntity.noContent().build();
    }
}