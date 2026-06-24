package com.sqai.strategies.service;

import com.kraken.dto.requests.v1.NotificationRequestDTO;
import com.kraken.models.Notification;
import com.kraken.models.User;
import com.kraken.repositories.UserRepository;
import com.kraken.services.v1.NotificationServiceInterface;
import com.sqai.strategies.entity.RiskAnalysis;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RiskAnalysisNotificationServiceTest {

    @Mock NotificationServiceInterface notificationService;
    @Mock UserRepository userRepository;

    RiskAnalysisNotificationService service;

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        service = new RiskAnalysisNotificationService(notificationService, userRepository);
    }

    // ── notifyAnalysisCompleted ───────────────────────────────────────────────

    @Test
    void notifyAnalysisCompleted_usuarioEncontrado_creaNotificacionInApp() {
        RiskAnalysis analysis = analisis(42L, 7L);

        User user = new User();
        user.setId("00000000-0000-0000-0000-000000000007");
        when(userRepository.findByIdAndDeletedAtIsNull("7"))
            .thenReturn(Optional.of(user));

        service.notifyAnalysisCompleted(analysis);

        ArgumentCaptor<NotificationRequestDTO> cap = ArgumentCaptor.forClass(NotificationRequestDTO.class);
        verify(notificationService).create(cap.capture());
        NotificationRequestDTO req = cap.getValue();
        assertEquals("00000000-0000-0000-0000-000000000007", req.getUserId());
        assertTrue(req.getTitle().contains("completado"));
        assertTrue(req.getMessage().contains("42"));
        assertEquals(Notification.NotificationType.SYSTEM, req.getNotificationType());
    }

    @Test
    void notifyAnalysisCompleted_usuarioNoEncontrado_noEnviaNotificacion() {
        RiskAnalysis analysis = analisis(10L, 99L);
        when(userRepository.findByIdAndDeletedAtIsNull("99"))
            .thenReturn(Optional.empty());

        service.notifyAnalysisCompleted(analysis);

        verify(notificationService, never()).create(any());
    }

    @Test
    void notifyAnalysisCompleted_createdByNull_noInteractaConRepositorio() {
        RiskAnalysis analysis = analisis(5L, null);

        service.notifyAnalysisCompleted(analysis);

        verifyNoInteractions(userRepository);
        verifyNoInteractions(notificationService);
    }

    @Test
    void notifyAnalysisCompleted_analysisNull_noLanzaExcepcion() {
        assertDoesNotThrow(() -> service.notifyAnalysisCompleted(null));
        verifyNoInteractions(userRepository);
        verifyNoInteractions(notificationService);
    }

    @Test
    void notifyAnalysisCompleted_notificationServiceLanzaExcepcion_noPropagaError() {
        RiskAnalysis analysis = analisis(20L, 3L);
        User user = new User();
        user.setId("00000000-0000-0000-0000-000000000003");
        when(userRepository.findByIdAndDeletedAtIsNull("3"))
            .thenReturn(Optional.of(user));
        doThrow(new RuntimeException("Notification DB error"))
            .when(notificationService).create(any());

        assertDoesNotThrow(() -> service.notifyAnalysisCompleted(analysis));
    }

    // ── notifyAnalysisAccepted ────────────────────────────────────────────────

    @Test
    void notifyAnalysisAccepted_usuarioEncontrado_creaNotificacionAceptado() {
        RiskAnalysis analysis = analisis(55L, 8L);
        User user = new User();
        user.setId("00000000-0000-0000-0000-000000000008");
        when(userRepository.findByIdAndDeletedAtIsNull("8"))
            .thenReturn(Optional.of(user));

        service.notifyAnalysisAccepted(analysis);

        ArgumentCaptor<NotificationRequestDTO> cap = ArgumentCaptor.forClass(NotificationRequestDTO.class);
        verify(notificationService).create(cap.capture());
        assertTrue(cap.getValue().getTitle().contains("aceptado"));
        assertTrue(cap.getValue().getMessage().contains("55"));
    }

    // ── notifyAnalysisFailedTimeout ───────────────────────────────────────────

    @Test
    void notifyAnalysisFailedTimeout_usuarioEncontrado_creaNotificacionTimeout() {
        RiskAnalysis analysis = analisis(77L, 9L);
        User user = new User();
        user.setId("00000000-0000-0000-0000-000000000009");
        when(userRepository.findByIdAndDeletedAtIsNull("9"))
            .thenReturn(Optional.of(user));

        service.notifyAnalysisFailedTimeout(analysis);

        ArgumentCaptor<NotificationRequestDTO> cap = ArgumentCaptor.forClass(NotificationRequestDTO.class);
        verify(notificationService).create(cap.capture());
        assertTrue(cap.getValue().getTitle().contains("tiempo"));
        assertTrue(cap.getValue().getMessage().contains("77"));
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private RiskAnalysis analisis(Long id, Long createdBy) {
        RiskAnalysis a = new RiskAnalysis();
        a.setId(id);
        a.setCreatedBy(createdBy);
        return a;
    }
}
