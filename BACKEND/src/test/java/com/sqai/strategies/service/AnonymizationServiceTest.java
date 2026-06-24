package com.sqai.strategies.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(classes = com.kraken.KrakenHydraApplication.class)
@org.springframework.test.context.ActiveProfiles("integration")
class AnonymizationServiceTest {

    @Autowired
    AnonymizationService anonymizationService;

    @Test
    void testFullAnonymization() {
        String input = "Juan Pérez, correo: juan.perez@email.com, cuenta: 1234567890, trabaja en AcmeCorp y usa el sistema Zeus.";
        AnonymizationService.AnonymizationResult result = anonymizationService.anonymize(input);
        assertTrue(result.anonymizedText().contains("[PERSONA]"));
        assertTrue(result.anonymizedText().contains("[EMAIL]"));
        assertTrue(result.anonymizedText().contains("[NUMERO_CUENTA]"));
        assertTrue(result.anonymizedText().contains("[EMPRESA]"));
        assertTrue(result.anonymizedText().contains("[SERVICIO_INTERNO]"));
        assertEquals(1, result.counts().getOrDefault("PERSONA", 0));
        assertEquals(1, result.counts().getOrDefault("EMAIL", 0));
        assertEquals(1, result.counts().getOrDefault("NUMERO_CUENTA", 0));
        assertEquals(1, result.counts().getOrDefault("EMPRESA", 0));
        assertEquals(1, result.counts().getOrDefault("SERVICIO_INTERNO", 0));
    }

    @Test
    void testJiraExclusion() {
        String input = "Ver ticket en Jira: https://jira.sqasa.co/browse/PROJ-123";
        AnonymizationService.AnonymizationResult result = anonymizationService.anonymize(input);
        assertEquals(input, result.anonymizedText());
        assertEquals(1, result.counts().getOrDefault("EXCLUDED", 0));
    }

    @Test
    void testNoSensitiveData() {
        String input = "Texto sin datos sensibles.";
        AnonymizationService.AnonymizationResult result = anonymizationService.anonymize(input);
        assertEquals(input, result.anonymizedText());
        assertTrue(result.counts().isEmpty());
    }

    // Agrega más tests para cada tipo de dato y edge cases
}
