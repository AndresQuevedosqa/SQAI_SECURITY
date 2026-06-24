package com.sqai.strategies.model;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import java.time.LocalDateTime;

class RiskAuditTest {
    @Test
    void testRiskAuditCreation() {
        KnowledgeRule rule = new KnowledgeRule("KR-002", "Otra regla", LocalDateTime.now());
        RiskAudit audit = new RiskAudit(rule, "CREATED", LocalDateTime.now());
        assertEquals("CREATED", audit.getAction());
        assertNotNull(audit.getTimestamp());
        assertEquals(rule, audit.getKnowledgeRule());
    }

    @Test
    void testRiskAuditKnowledgeRuleNotNull() {
        Exception exception = assertThrows(NullPointerException.class, () -> {
            new RiskAudit(null, "CREATED", LocalDateTime.now());
        });
        assertNotNull(exception);
    }
}
