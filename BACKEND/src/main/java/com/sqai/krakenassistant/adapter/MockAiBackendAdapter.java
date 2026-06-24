package com.sqai.krakenassistant.adapter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sqai.krakenassistant.service.KrakenAiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.List;

/**
 * Mock del LLM para entornos de test y desarrollo.
 * Activado cuando kraken-assistant.ai.mock-enabled=true.
 *
 * Comportamientos disponibles (kraken-assistant.ai.mock-behavior):
 *   SUCCESS       — 3 pasos válidos en español (default)
 *   TIMEOUT       — lanza KRAKEN_AI_007
 *   EMPTY         — retorna steps:[] (el service lo falla con KRAKEN_AI_004)
 *   MALFORMED     — lanza KRAKEN_AI_004 simulando JSON inválido
 *   NON_SPANISH   — lanza KRAKEN_AI_004 simulando respuesta en inglés
 *   NONSEQUENTIAL — lanza KRAKEN_AI_004 simulando orden no secuencial
 */
@Component
@ConditionalOnProperty(name = "kraken-assistant.ai.mock-enabled", havingValue = "true")
public class MockAiBackendAdapter extends AiBackendAdapter {

    private static final Logger log = LoggerFactory.getLogger(MockAiBackendAdapter.class);

    @Value("${kraken-assistant.ai.mock-behavior:SUCCESS}")
    private String mockBehavior;

    /** Permite sobreescribir el comportamiento en tiempo de prueba sin reiniciar el contexto. */
    public void setMockBehavior(String behavior) { this.mockBehavior = behavior; }

    public MockAiBackendAdapter(
            @Qualifier("krakenAssistantRestTemplate") RestTemplate restTemplate,
            ObjectMapper objectMapper) {
        super(restTemplate, objectMapper);
    }

    @Override
    public AiResponse generateSteps(String maskedText, String inputType) {
        log.info("MockAiBackendAdapter: behavior={} inputType={}", mockBehavior, inputType);

        return switch (mockBehavior.toUpperCase()) {
            case "TIMEOUT" -> throw new KrakenAiException(
                    "KRAKEN_AI_007_AI_TIMEOUT", HttpStatus.GATEWAY_TIMEOUT,
                    "Mock: simulated LLM timeout");

            case "EMPTY" -> buildResponse(List.of(), "{}");

            case "MALFORMED" -> throw new KrakenAiException(
                    "KRAKEN_AI_004_AI_INVALID_RESPONSE", HttpStatus.BAD_GATEWAY,
                    "Mock: simulated malformed JSON from LLM");

            case "NON_SPANISH" -> throw new KrakenAiException(
                    "KRAKEN_AI_004_AI_INVALID_RESPONSE", HttpStatus.BAD_GATEWAY,
                    "Mock: simulated non-Spanish LLM response");

            case "NONSEQUENTIAL" -> throw new KrakenAiException(
                    "KRAKEN_AI_004_AI_INVALID_RESPONSE", HttpStatus.BAD_GATEWAY,
                    "Mock: simulated non-sequential step order");

            // Devuelve pasos válidos pero sin ninguna coincidencia en el catálogo (TE-07)
            case "NO_MATCH" -> buildNoMatchResponse();

            default -> buildSuccessResponse();
        };
    }

    private AiResponse buildSuccessResponse() {
        AiStep step1 = new AiStep();
        step1.setOrder(1);
        step1.setText("Abrir el navegador en la URL del sistema bajo prueba");
        step1.setSuggestedActionLabel("Abrir navegador en URL");

        AiStep step2 = new AiStep();
        step2.setOrder(2);
        step2.setText("Ingresar el usuario y la contraseña en los campos del formulario de login");
        step2.setSuggestedActionLabel("Ingresar texto en campo");

        AiStep step3 = new AiStep();
        step3.setOrder(3);
        step3.setText("Verificar que el mensaje de bienvenida es visible en la página");
        step3.setSuggestedActionLabel("Verificar texto en página");

        String raw = "{\"steps\":[{\"order\":1,\"text\":\"Abrir el navegador en la URL del sistema bajo prueba\"}," +
                "{\"order\":2,\"text\":\"Ingresar el usuario y la contraseña en los campos del formulario de login\"}," +
                "{\"order\":3,\"text\":\"Verificar que el mensaje de bienvenida es visible en la página\"}]}";

        return buildResponse(List.of(step1, step2, step3), raw);
    }

    private AiResponse buildNoMatchResponse() {
        AiStep step1 = new AiStep();
        step1.setOrder(1);
        step1.setText("xyzzy frobnicator incompatible token kraken test 001");

        AiStep step2 = new AiStep();
        step2.setOrder(2);
        step2.setText("quux bazbar no match unique step kraken test 002");

        String raw = "{\"steps\":[{\"order\":1,\"text\":\"xyzzy frobnicator incompatible token kraken test 001\"}," +
                "{\"order\":2,\"text\":\"quux bazbar no match unique step kraken test 002\"}]}";
        return buildResponse(List.of(step1, step2), raw);
    }

    private AiResponse buildResponse(java.util.List<AiStep> steps, String raw) {
        AiResponse response = new AiResponse();
        response.setSteps(steps);
        response.setRaw(raw);
        return response;
    }
}
