package com.sqai.strategies.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * BE-05 — Detección de datos sensibles / PII en textos de entrada.
 * Implementa los 6 patrones documentados en Tech Spec sección 4.3.
 */
@Service
public class SensitiveDataDetectorService {

    // Tech Spec sección 4.3 — 6 patrones de detección
    private static final Pattern EMAIL_PATTERN =
        Pattern.compile("[a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,}");

    private static final Pattern API_KEY_PATTERN =
        Pattern.compile("sk-[a-zA-Z0-9]{16,}");

    private static final Pattern JWT_PATTERN =
        Pattern.compile("eyJ[a-zA-Z0-9_-]+\\.eyJ[a-zA-Z0-9_-]+\\.[a-zA-Z0-9_-]+");

    private static final Pattern CARD_PATTERN =
        Pattern.compile("\\b(?:\\d[ \\-]*?){13,16}\\b");

    private static final Pattern SSN_PATTERN =
        Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b");

    private static final Pattern PRIVATE_KEY_PATTERN =
        Pattern.compile("-----BEGIN (RSA |EC |DSA )?PRIVATE KEY-----");

    /** Result of a detection scan. */
    public record DetectionResult(boolean hasSensitiveData, List<String> detectedTypes) {
        public static DetectionResult clean() {
            return new DetectionResult(false, List.of());
        }
    }

    /**
     * Scans {@code input} for all 6 PII pattern types.
     *
     * @param input text to scan (must not be null)
     * @return DetectionResult with flag and list of detected types
     */
    public DetectionResult detect(String input) {
        if (input == null || input.isBlank()) {
            return DetectionResult.clean();
        }

        List<String> found = new ArrayList<>();

        if (EMAIL_PATTERN.matcher(input).find())       found.add("email");
        if (API_KEY_PATTERN.matcher(input).find())     found.add("API key/token");
        if (JWT_PATTERN.matcher(input).find())         found.add("JWT");
        if (CARD_PATTERN.matcher(input).find())        found.add("número de tarjeta");
        if (SSN_PATTERN.matcher(input).find())         found.add("SSN");
        if (PRIVATE_KEY_PATTERN.matcher(input).find()) found.add("clave privada");

        return new DetectionResult(!found.isEmpty(), List.copyOf(found));
    }

    /**
     * Convenience method: returns the first detected type or null if clean.
     * Preserves backward-compatibility with the legacy inline detectPii() call.
     */
    public String detectFirstType(String input) {
        DetectionResult result = detect(input);
        return result.hasSensitiveData() ? result.detectedTypes().get(0) : null;
    }
}
