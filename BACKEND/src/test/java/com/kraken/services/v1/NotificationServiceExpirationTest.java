package com.kraken.services.v1;

import com.kraken.models.Notification;
import com.kraken.repositories.NotificationRepository;
import com.kraken.utilities.SecurityUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.modelmapper.ModelMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitarios para NotificationService.createExpirationNotification().
 * Verifica que la notificación de expiración por no validación se persiste
 * correctamente con todos los campos requeridos.
 */
@ExtendWith(MockitoExtension.class)
class NotificationServiceExpirationTest {

    @Mock
    private NotificationRepository notificationRepository;

    @Mock
    private ModelMapper modelMapper;

    @Mock
    private SecurityUtils securityUtils;

    @InjectMocks
    private NotificationService notificationService;

    // ─── helpers ──────────────────────────────────────────────────────────────

    private ArgumentCaptor<Notification> llamarYCapturar(String userId, String caseId) {
        when(notificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        notificationService.createExpirationNotification(userId, caseId);
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        return captor;
    }

    // ─── Tests de persistencia ────────────────────────────────────────────────

    @Test
    void createExpirationNotification_invocaRepositorioSaveUnaVez() {
        when(notificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        notificationService.createExpirationNotification("user-001", "case-123");

        verify(notificationRepository, times(1)).save(any(Notification.class));
    }

    // ─── Tests de contenido de la notificación ────────────────────────────────

    @Test
    void createExpirationNotification_mensajeEsElEsperadoPorElBug() {
        ArgumentCaptor<Notification> captor = llamarYCapturar("user-001", "case-123");

        assertThat(captor.getValue().getMessage())
                .isEqualTo("Tu caso de prueba recomendado no fue validado dentro del plazo "
                        + "establecido y ha sido eliminado automáticamente.");
    }

    @Test
    void createExpirationNotification_tituloEsElEsperado() {
        ArgumentCaptor<Notification> captor = llamarYCapturar("user-001", "case-123");

        assertThat(captor.getValue().getTitle())
                .isEqualTo("Caso de prueba eliminado automáticamente");
    }

    @Test
    void createExpirationNotification_tipoNotificacionEsSYSTEM() {
        ArgumentCaptor<Notification> captor = llamarYCapturar("user-001", "case-123");

        assertThat(captor.getValue().getNotificationType())
                .isEqualTo(Notification.NotificationType.SYSTEM);
    }

    @Test
    void createExpirationNotification_asignaUserIdDelUsuarioAfectado() {
        ArgumentCaptor<Notification> captor = llamarYCapturar("user-007", "case-abc");

        assertThat(captor.getValue().getUserId()).isEqualTo("user-007");
    }

    @Test
    void createExpirationNotification_isReadEsFalseAlCrear() {
        ArgumentCaptor<Notification> captor = llamarYCapturar("user-001", "case-123");

        assertThat(captor.getValue().isRead()).isFalse();
    }

    // ─── Tests de campos que NO deben estar seteados ─────────────────────────

    @Test
    void createExpirationNotification_noSetTestAutomationId() {
        // Regression: antes del fix se asignaba testCaseId en testAutomationId
        // lo que era semánticamente incorrecto.
        ArgumentCaptor<Notification> captor = llamarYCapturar("user-001", "case-123");

        assertThat(captor.getValue().getTestAutomationId()).isNull();
    }

    @Test
    void createExpirationNotification_noSetTestExecutionId() {
        ArgumentCaptor<Notification> captor = llamarYCapturar("user-001", "case-123");

        assertThat(captor.getValue().getTestExecutionId()).isNull();
    }

    // ─── Tests de independencia entre llamadas ────────────────────────────────

    @Test
    void createExpirationNotification_cadaLlamadaUsaElUserIdPropio() {
        when(notificationRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        notificationService.createExpirationNotification("user-A", "case-1");
        notificationService.createExpirationNotification("user-B", "case-2");

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository, times(2)).save(captor.capture());

        assertThat(captor.getAllValues()).extracting(Notification::getUserId)
                .containsExactly("user-A", "user-B");
    }
}
