package com.sqai.strategies.service;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TextNormalizationServiceTest {
    @Test
    void testNormalizeReturnsInputForEmptyString() {
        TextNormalizationService service = new TextNormalizationServiceImpl();
        String result = service.normalize("");
        assertEquals("", result);
    }

    @Test
    void testNormalizeLowercaseAndTildes() {
        TextNormalizationService service = new TextNormalizationServiceImpl();
        String input = "Árboles y PÁJAROS están aquí. Niño, acción, útil.";
        String expected = "arboles y pajaros estan aqui nino accion util";
        assertEquals(expected, service.normalize(input));
    }

    @Test
    void testNormalizeRemovesSpecialCharacters() {
        TextNormalizationService service = new TextNormalizationServiceImpl();
        String input = "¡Hola! ¿Cómo estás? #Bien @2026";
        String expected = "hola como estas bien 2026";
        assertEquals(expected, service.normalize(input));
    }

    @Test
    void testNormalizeRemovesExtraSpacesAndNewlines() {
        TextNormalizationService service = new TextNormalizationServiceImpl();
        String input = "Texto   con   espacios\n\ty saltos\r\nde línea.";
        String expected = "texto con espacios y saltos de linea";
        assertEquals(expected, service.normalize(input));
    }

    @Test
    void testNormalizeNullInput() {
        TextNormalizationService service = new TextNormalizationServiceImpl();
        assertNull(service.normalize(null));
    }
}
