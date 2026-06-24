package com.sqai.strategies.service;

import com.kraken.dto.requests.v1.NotificationRequestDTO;
import com.kraken.models.Notification;
import com.kraken.repositories.UserRepository;
import com.kraken.services.v1.NotificationServiceInterface;
import com.sqai.strategies.entity.RiskAnalysis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class RiskAnalysisNotificationService {

    private static final Logger log = LoggerFactory.getLogger(RiskAnalysisNotificationService.class);

    private final NotificationServiceInterface notificationService;
    private final UserRepository userRepository;

    public RiskAnalysisNotificationService(NotificationServiceInterface notificationService,
                                           UserRepository userRepository) {
        this.notificationService = notificationService;
        this.userRepository = userRepository;
    }

    /**
     * B-29 paso 13 — envía notificación in-app RISK_ANALYSIS_COMPLETED al creador.
     * Silenciosa ante fallos: no interrumpe el pipeline si el usuario no existe.
     */
    public void notifyAnalysisCompleted(RiskAnalysis analysis) {
        if (analysis == null) return;
        sendInApp(analysis, "Análisis de riesgo completado",
            "Tu análisis de riesgo #" + analysis.getId() + " fue generado exitosamente.");
    }

    /**
     * B-30 — notificación cuando el análisis es aceptado.
     */
    public void notifyAnalysisAccepted(RiskAnalysis analysis) {
        if (analysis == null) return;
        sendInApp(analysis, "Análisis de riesgo aceptado",
            "El análisis de riesgo #" + analysis.getId() + " fue aceptado.");
    }

    /**
     * B-32 — notificación cuando el análisis falla por timeout.
     */
    public void notifyAnalysisFailedTimeout(RiskAnalysis analysis) {
        if (analysis == null) return;
        sendInApp(analysis, "Análisis de riesgo fallido por tiempo de espera",
            "El análisis de riesgo #" + analysis.getId() + " superó el tiempo máximo y fue marcado como FALLIDO.");
    }

    private void sendInApp(RiskAnalysis analysis, String title, String message) {
        if (analysis.getCreatedBy() == null) return;
        try {
            userRepository.findByIdAndDeletedAtIsNull(analysis.getCreatedBy().toString())
                .ifPresent(user -> {
                    NotificationRequestDTO req = new NotificationRequestDTO();
                    req.setUserId(user.getId());
                    req.setTitle(title);
                    req.setMessage(message);
                    req.setNotificationType(Notification.NotificationType.SYSTEM);
                    notificationService.create(req);
                });
        } catch (Exception ex) {
            log.warn("[RiskAnalysis:{}] No se pudo enviar notificación '{}': {}",
                analysis.getId(), title, ex.getMessage());
        }
    }
}
