package com.sqai.strategies.service;

import com.kraken.KrakenHydraApplication;
import com.sqai.strategies.constants.SystemActors;
import com.sqai.strategies.entity.RiskAnalysis;
import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.repository.RiskAnalysisRepository;
import com.sqai.strategies.repository.RiskAuditLogRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * B-32: Tests de integración — TimeoutMonitor contra MySQL real.
 *
 * Comportamiento verificado:
 * - checkTimeouts(): análisis EN_PROGRESO expirado → FALLIDO + errorMessage TIMEOUT en BD
 * - checkTimeouts(): persiste audit log TIMEOUT con SYSTEM_ACTOR_ID como createdBy
 * - checkTimeouts(): análisis reciente → no afectado
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
class TimeoutMonitorIntegrationTest {

    @Autowired private TimeoutMonitor timeoutMonitor;
    @Autowired private RiskAnalysisRepository riskAnalysisRepository;
    @Autowired private RiskAuditLogRepository riskAuditLogRepository;

    private Long savedAnalysisId;

    @BeforeEach
    void setUp() {
        savedAnalysisId = null;
    }

    @AfterEach
    void cleanup() {
        if (savedAnalysisId != null) {
            riskAuditLogRepository.findAll().stream()
                .filter(l -> savedAnalysisId.equals(l.getEntityId())
                          && "RiskAnalysis".equals(l.getEntityType()))
                .forEach(l -> riskAuditLogRepository.deleteById(l.getId()));
            riskAnalysisRepository.deleteById(savedAnalysisId);
        }
    }

    @Test
    void checkTimeouts_b32_analisisExpirado_marcaFallidoYAuditaEnMySQL() {
        // Arrange: análisis EN_PROGRESO creado hace 2 horas (supera cualquier timeout configurado)
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setOrgId(1L);
        analysis.setContext("b32-integration-test");
        analysis.setGlobalScore(0);
        analysis.setInputDocuments("[]");
        analysis.setCreatedBy(1L);
        analysis.setCreatedAt(LocalDateTime.now().minusHours(2));
        analysis.setStatus("EN_PROGRESO");
        RiskAnalysis saved = riskAnalysisRepository.save(analysis);
        savedAnalysisId = saved.getId();

        // Act
        timeoutMonitor.checkTimeouts();

        // V1: estado FALLIDO persistido en BD
        RiskAnalysis fromDb = riskAnalysisRepository.findById(savedAnalysisId).orElseThrow();
        assertEquals("FALLIDO", fromDb.getStatus(),
            "El análisis expirado debe quedar FALLIDO en BD");
        assertEquals("TIMEOUT", fromDb.getErrorMessage(),
            "El errorMessage debe ser TIMEOUT");

        // V2: audit log TIMEOUT persistido con actor de sistema
        List<RiskAuditLog> logs = riskAuditLogRepository.findAll().stream()
            .filter(l -> "TIMEOUT".equals(l.getAction())
                      && "RiskAnalysis".equals(l.getEntityType())
                      && savedAnalysisId.equals(l.getEntityId()))
            .toList();
        assertFalse(logs.isEmpty(), "Debe existir audit log TIMEOUT en MySQL");
        assertEquals(SystemActors.SYSTEM_ACTOR_ID, logs.get(0).getCreatedBy(),
            "El audit log TIMEOUT debe registrar SYSTEM_ACTOR_ID como createdBy");
        assertEquals(1L, logs.get(0).getOrgId());

        System.out.println("[B-32 IT] checkTimeouts: analysisId=" + savedAnalysisId
            + " → FALLIDO, audit TIMEOUT createdBy=" + logs.get(0).getCreatedBy());
    }

    @Test
    void checkTimeouts_b32_analisisReciente_noAfectado() {
        // Arrange: análisis EN_PROGRESO creado hace 1 minuto (no expirado)
        RiskAnalysis analysis = new RiskAnalysis();
        analysis.setOrgId(1L);
        analysis.setContext("b32-reciente-test");
        analysis.setGlobalScore(0);
        analysis.setInputDocuments("[]");
        analysis.setCreatedBy(1L);
        analysis.setCreatedAt(LocalDateTime.now().minusMinutes(1));
        analysis.setStatus("EN_PROGRESO");
        RiskAnalysis saved = riskAnalysisRepository.save(analysis);
        savedAnalysisId = saved.getId();

        // Act
        timeoutMonitor.checkTimeouts();

        // V1: sigue EN_PROGRESO — no debe haber sido tocado
        RiskAnalysis fromDb = riskAnalysisRepository.findById(savedAnalysisId).orElseThrow();
        assertEquals("EN_PROGRESO", fromDb.getStatus(),
            "Un análisis reciente no debe ser marcado FALLIDO por el timeout monitor");

        // V2: sin audit log TIMEOUT para este análisis
        List<RiskAuditLog> logs = riskAuditLogRepository.findAll().stream()
            .filter(l -> "TIMEOUT".equals(l.getAction())
                      && savedAnalysisId.equals(l.getEntityId()))
            .toList();
        assertTrue(logs.isEmpty(), "No debe existir audit log TIMEOUT para un análisis reciente");

        System.out.println("[B-32 IT] análisis reciente no afectado: analysisId=" + savedAnalysisId);
    }
}
