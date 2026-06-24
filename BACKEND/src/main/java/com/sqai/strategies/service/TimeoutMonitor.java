package com.sqai.strategies.service;

import com.sqai.strategies.constants.SystemActors;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.repository.RiskAnalysisRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Servicio para monitoreo y manejo de timeouts en procesos críticos.
 * Marca análisis en estado EN_PROGRESO como FALLIDO si exceden el timeout configurado.
 */
@Component
public class TimeoutMonitor {

    private final RiskAnalysisRepository riskAnalysisRepository;
    private final RiskAnalysisService riskAnalysisService;
    private final RiskAnalysisNotificationService notificationService;
    private final RiskAuditLogService riskAuditLogService;

    @Value("${feat10.timeout-monitor.timeout-minutes:30}")
    private long timeoutMinutes;

    public TimeoutMonitor(RiskAnalysisRepository riskAnalysisRepository,
                          RiskAnalysisService riskAnalysisService,
                          RiskAnalysisNotificationService notificationService,
                          RiskAuditLogService riskAuditLogService) {
        this.riskAnalysisRepository = riskAnalysisRepository;
        this.riskAnalysisService = riskAnalysisService;
        this.notificationService = notificationService;
        this.riskAuditLogService = riskAuditLogService;
    }

    /**
     * Tarea programada que revisa análisis en progreso y marca como FALLIDO los que exceden el timeout.
     */
    @Scheduled(fixedDelayString = "${feat10.timeout-monitor.interval-ms:60000}")
    @Transactional
    public void checkTimeouts() {
        LocalDateTime limit = LocalDateTime.now().minusMinutes(timeoutMinutes);
        List<RiskAnalysis> expired = riskAnalysisRepository.findByStatusAndCreatedAtBefore("EN_PROGRESO", limit);
        for (RiskAnalysis analysis : expired) {
            analysis.setStatus("FALLIDO");
            analysis.setErrorMessage("TIMEOUT");
            riskAnalysisRepository.save(analysis);

            RiskAuditLog auditLog = new RiskAuditLog();
            auditLog.setAction("TIMEOUT");
            auditLog.setEntityType("RiskAnalysis");
            auditLog.setEntityId(analysis.getId());
            auditLog.setOrgId(analysis.getOrgId());
            auditLog.setCreatedBy(SystemActors.SYSTEM_ACTOR_ID);
            auditLog.setCreatedAt(LocalDateTime.now());
            riskAuditLogService.save(auditLog);

            notificationService.notifyAnalysisFailedTimeout(analysis);
        }
    }

    // Métodos legacy (pueden eliminarse si no se usan)
    public void registerTimeout(String operationId, long timeoutMs) {
        // (Opcional) Implementar si se requiere registro manual de timeouts
    }

    public void cancelTimeout(String operationId) {
        // (Opcional) Implementar si se requiere cancelación manual
    }

    public boolean isTimedOut(String operationId) {
        // (Opcional) Implementar si se requiere consulta manual
        return false;
    }
}
