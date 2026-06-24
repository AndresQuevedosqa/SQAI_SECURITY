package com.kraken.jobs;
import com.kraken.models.TestCase;
import com.kraken.models.TestCaseDiscardHistory;
import com.kraken.models.Organization;
import com.kraken.repositories.TestCaseRepository;
import com.kraken.repositories.TestCaseDiscardHistoryRepository;
import com.kraken.services.v1.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
/**
 * Job programado que elimina automáticamente los casos de prueba recomendados
 * que no fueron validados en un plazo de 7 días.
 * Registra la acción en el historial y notifica al analista.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TestCaseExpirationJob {
    private static final String VALIDATION_STATUS_RECOMMENDED = "RECOMMENDED";
    private static final String CASE_TYPE_RECOMENDADO = "RECOMENDADO";

    private final TestCaseRepository testCaseRepository;
    private final TestCaseDiscardHistoryRepository historyRepository;
    private final NotificationService notificationService;

    /**
     * Se ejecuta todos los días a las 5 PM.
     */
    @Scheduled(cron = "0 0 17 * * ?")
    public void expireOldTestCases() {
        LocalDateTime limite = LocalDateTime.now().minusDays(7);
        List<TestCase> expirados = testCaseRepository
                .findByValidationStatusAndCreatedAtBeforeAndIsApprovedFalseAndDeletedAtIsNull(
                        VALIDATION_STATUS_RECOMMENDED, limite);

        log.info("[ExpirationJob] Casos recomendados expirados encontrados: {}", expirados.size());

        for (TestCase testCase : expirados) {
            procesarCasoExpirado(testCase);
        }
    }

    /**
     * Procesa cada caso de forma independiente con su propia transacción,
     * de modo que un fallo en un caso no revierte los ya procesados.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void procesarCasoExpirado(TestCase testCase) {
        try {
            // 1. Registrar en historial
            TestCaseDiscardHistory history = new TestCaseDiscardHistory();
            history.setTestAutomationId(testCase.getRandomId() != null ? testCase.getRandomId() : testCase.getTestAutomationId());
            history.setDiscardedBy(testCase.getCreatedBy().getId());
            history.setCreatedBy(testCase.getCreatedBy().getId());
            history.setCaseType(CASE_TYPE_RECOMENDADO);
            history.setReason("expiración por no validación");
            history.setStatus("DISCARDED");
            history.setDiscardedAt(LocalDateTime.now());

            String orgId = resolverOrganizacionId(testCase);
            if (orgId != null) {
                history.setOrganizationId(orgId);
            } else {
                log.warn("[ExpirationJob] Caso {} sin organización resoluble, se omite historial.",
                    testCase.getRandomId() != null ? testCase.getRandomId() : testCase.getTestAutomationId());
            }

            historyRepository.save(history);

            // 2. Notificar al analista
            notificationService.createExpirationNotification(
                    testCase.getCreatedBy().getId(),
                    (testCase.getRandomId() != null ? testCase.getRandomId() : testCase.getTestAutomationId())
            );

            // 3. Eliminar el caso
            testCaseRepository.delete(testCase);

            log.info("[ExpirationJob] Caso {} procesado: historial guardado, notificación enviada, caso eliminado.",
                    testCase.getRandomId() != null ? testCase.getRandomId() : testCase.getTestAutomationId());

        } catch (Exception e) {
            log.error("[ExpirationJob] Error procesando caso {}: {}", testCase.getRandomId() != null ? testCase.getRandomId() : testCase.getTestAutomationId(), e.getMessage(), e);
        }
    }

    /**
     * Resuelve el organizationId del caso con cascada de fallbacks:
     * 1. Organización predeterminada del usuario creador.
     * 2. Organización de la LibraryApplication a la que pertenece el caso.
     * 3. Primera organización activa del usuario.
     */
    private String resolverOrganizacionId(TestCase testCase) {
        // Nivel 1: org. predeterminada del usuario

        Organization defaultOrg = testCase.getCreatedBy().getDefaultOrganization();
        if (defaultOrg != null) {
            return defaultOrg.getId();
        }

        // Nivel 2: org. de la LibraryApplication del caso (siempre presente por constraint NOT NULL)
        if (testCase.getLibraryApplication() != null
                && testCase.getLibraryApplication().getOrganizationId() != null) {
            log.debug("[ExpirationJob] Caso {}: usando org de LibraryApplication como fallback.",
                    testCase.getRandomId() != null ? testCase.getRandomId() : testCase.getTestAutomationId());
            return testCase.getLibraryApplication().getOrganizationId();
        }

        // Nivel 3: primera org. activa del usuario
        return testCase.getCreatedBy().getOrganizations().stream()
                .filter(uo -> uo.getDeletedAt() == null)
                .map(uo -> uo.getOrganization().getId())
                .findFirst()
                .orElse(null);
    }
}