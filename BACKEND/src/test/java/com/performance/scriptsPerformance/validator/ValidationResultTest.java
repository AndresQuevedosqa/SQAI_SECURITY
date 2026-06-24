package com.performance.scriptsPerformance.validator;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ValidationResultTest {

    @Test
    void should_beValid_whenNoErrorsGiven() {
        ValidationResult result = ValidationResult.builder().build();

        assertTrue(result.isValid());
        assertFalse(result.hasWarnings());
    }

    @Test
    void should_beInvalid_whenErrorAdded() {
        ValidationResult result = ValidationResult.builder().build();
        result.addError("Error de prueba");

        assertFalse(result.isValid());
    }

    @Test
    void should_haveWarnings_whenWarningAdded() {
        ValidationResult result = ValidationResult.builder().build();
        result.addWarning("Warning de prueba");

        assertTrue(result.hasWarnings());
        assertTrue(result.isValid());
    }

    @Test
    void should_mergeErrorsAndWarnings_whenMergeGivenOtherResult() {
        ValidationResult base = ValidationResult.builder().build();
        base.addError("E1");

        ValidationResult other = ValidationResult.builder().build();
        other.addWarning("W1");
        other.addErrors(List.of("E2", "E3"));

        base.merge(other);

        assertFalse(base.isValid());
        assertTrue(base.hasWarnings());
        assertTrue(base.getErrors().size() == 3);
        assertTrue(base.getWarnings().size() == 1);
    }

    @Test
    void should_returnSuccessSummary_whenNoIssues() {
        ValidationResult result = ValidationResult.builder().build();

        String summary = result.getSummary();

        assertTrue(summary.contains("Validación exitosa"));
    }

    @Test
    void should_returnDetailedSummary_whenHasErrorsAndWarnings() {
        ValidationResult result = ValidationResult.builder().build();
        result.addError("URL inválida");
        result.addWarning("Timeout alto");

        String summary = result.getSummary();

        assertTrue(summary.contains("Errores"));
        assertTrue(summary.contains("Advertencias"));
        assertTrue(summary.contains("URL inválida"));
        assertTrue(summary.contains("Timeout alto"));
    }
}
