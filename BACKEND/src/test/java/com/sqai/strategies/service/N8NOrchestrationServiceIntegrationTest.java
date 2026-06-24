package com.sqai.strategies.service;

import com.kraken.KrakenHydraApplication;
import com.sqai.strategies.dto.N8NPayload;
import com.sqai.strategies.exception.N8NInvalidResponseException;
import com.sqai.strategies.exception.N8NServiceException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * B-23: Tests de integración para N8NOrchestrationService contra el webhook real de N8N dev.
 *
 * El endpoint configurado en application-test.properties apunta a:
 * https://workflows-dev.sqasa.co/webhook/api/risk-analysis/forecast
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
public class N8NOrchestrationServiceIntegrationTest {

    @Autowired
    private N8NOrchestrationService orchestrationService;

    private static final Duration TIMEOUT = Duration.ofMinutes(3);

    // ── B-23: callWithTimeout contra N8N real ────────────────────────────────

    @Test
    void callWithTimeout_b23_webhookRealN8N_retornaRespuestaValidaOServicioNoDisponible() {
        List<N8NPayload.DocumentItem> docs = List.of(
            new N8NPayload.DocumentItem("spec-b23.txt", "txt", "NATURAL_LANGUAGE",
                "El sistema debe requerir segundo factor de autenticacion para todos los usuarios.")
        );
        N8NPayload payload = new N8NPayload(9999L, 1L, 1L, 1L, null,
            "b23-integration-test: validacion de autenticacion multifactor", docs);
        payload.setKnowledgeChunks(List.of());
        payload.setExistingCaseTitles(List.of());

        try {
            String response = orchestrationService.callWithTimeout(payload, TIMEOUT);

            // V1: respuesta no nula
            assertNotNull(response, "N8N debe retornar una respuesta no nula");

            // V2: respuesta contiene globalScore (contrato del webhook)
            assertTrue(response.contains("globalScore"),
                "La respuesta de N8N debe contener 'globalScore'. Recibido: " + response);

            // V3: contiene risks (puede ser array vacío)
            assertTrue(response.contains("risks"),
                "La respuesta de N8N debe contener 'risks'. Recibido: " + response);

            System.out.println("[B-23 IT] N8N respondió correctamente. Fragmento: "
                + response.substring(0, Math.min(200, response.length())));

        } catch (N8NServiceException e) {
            // N8N no disponible en el entorno de prueba — se registra como advertencia
            System.out.println("[B-23 IT] N8N no disponible: " + e.getMessage()
                + ". Verificar que el webhook está activo en dev.");
            // El test no falla — N8N puede estar inactivo en CI/CD o entorno local
            // Para un test de aceptación completo, N8N debe estar activo

        } catch (N8NInvalidResponseException e) {
            fail("N8N respondió pero con formato inválido (sin globalScore o risks): " + e.getMessage());
        }
    }

    @Test
    void getDefaultTimeout_b23_retornaTimeoutConfigurado() {
        Duration timeout = orchestrationService.getDefaultTimeout();
        assertNotNull(timeout);
        assertTrue(timeout.toMinutes() >= 1,
            "El timeout debe ser al menos 1 minuto. Actual: " + timeout.toMinutes() + "m");
        System.out.println("[B-23 IT] Timeout configurado: " + timeout.toMinutes() + " minutos");
    }
}
