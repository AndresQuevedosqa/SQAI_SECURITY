package com.sqai.strategies.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDateTime;

class KnowledgeRuleTest {
    @Test
    void testKnowledgeRuleCreation() {
        KnowledgeRule rule = new KnowledgeRule("KR-001", "Descripción de prueba", LocalDateTime.now());
        assertEquals("KR-001", rule.getCode());
        assertEquals("Descripción de prueba", rule.getDescription());
        assertNotNull(rule.getCreatedAt());
    }

    @Test
    void testKnowledgeRuleCodeNotNull() {
        Exception exception = assertThrows(NullPointerException.class, () -> {
            new KnowledgeRule(null, "desc", LocalDateTime.now());
        });
        assertNotNull(exception);
    }

    @Test
    void testKnowledgeRuleCodeUnique() {
        // Simulación: en integración, se debe intentar persistir dos entidades con el mismo code y esperar excepción de constraint
        // Aquí solo se deja el placeholder
        // assertThrows(DataIntegrityViolationException.class, ...);
    }
}
