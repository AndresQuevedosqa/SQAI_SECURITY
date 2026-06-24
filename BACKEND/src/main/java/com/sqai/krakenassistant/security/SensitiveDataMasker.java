package com.sqai.krakenassistant.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import jakarta.annotation.PostConstruct;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Enmascara datos sensibles antes de enviarlos al LLM externo (D-T-G, D-T-M).
 * Los patterns se configuran en application.properties (no hardcodeados).
 * Reutilizable por otros features de IA.
 */
@Component
public class SensitiveDataMasker {

    // Set canónico V1 — todo cambio requiere review de seguridad (D-T-M)
    @Value("${kraken-assistant.masking.patterns.credentials}")
    private String credentialsPattern;

    @Value("${kraken-assistant.masking.patterns.tokens}")
    private String tokensPattern;

    @Value("${kraken-assistant.masking.patterns.emails}")
    private String emailsPattern;

    @Value("${kraken-assistant.masking.patterns.personal-ids}")
    private String personalIdsPattern;

    @Value("${kraken-assistant.masking.patterns.financial}")
    private String financialPattern;

    @Value("${kraken-assistant.masking.min-meaningful-chars:20}")
    private int minMeaningfulChars;

    private Map<String, Pattern> compiledPatterns;
    private Map<String, String> placeholders;

    @PostConstruct
    void init() {
        compiledPatterns = new LinkedHashMap<>();
        compiledPatterns.put("credentials", Pattern.compile(credentialsPattern));
        compiledPatterns.put("tokens",      Pattern.compile(tokensPattern));
        compiledPatterns.put("emails",      Pattern.compile(emailsPattern));
        compiledPatterns.put("personal-ids",Pattern.compile(personalIdsPattern));
        compiledPatterns.put("financial",   Pattern.compile(financialPattern));

        placeholders = new LinkedHashMap<>();
        placeholders.put("credentials",  "<CREDENTIAL>");
        placeholders.put("tokens",       "<TOKEN>");
        placeholders.put("emails",       "<EMAIL>");
        placeholders.put("personal-ids", "<ID_PERSONAL>");
        placeholders.put("financial",    "<CARD_NUMBER>");
    }

    /**
     * Enmascara todos los tipos de datos sensibles en el texto de entrada.
     *
     * @param text texto a enmascarar (input_text del usuario)
     * @return resultado con texto enmascarado, flag de aplicación y flag de improcesable
     */
    public MaskingResult mask(String text) {
        if (text == null || text.isBlank()) {
            return new MaskingResult(text, false, false);
        }

        String masked = text;
        boolean applied = false;

        for (Map.Entry<String, Pattern> entry : compiledPatterns.entrySet()) {
            String type = entry.getKey();
            Matcher m = entry.getValue().matcher(masked);
            StringBuffer sb = new StringBuffer();
            boolean foundInType = false;
            while (m.find()) {
                m.appendReplacement(sb, Matcher.quoteReplacement(placeholders.get(type)));
                foundInType = true;
            }
            m.appendTail(sb);
            if (foundInType) {
                masked = sb.toString();
                applied = true;
            }
        }

        boolean unprocessable = isMeaningfulContentTooShort(masked);
        return new MaskingResult(masked, applied, unprocessable);
    }

    /**
     * Determina si el contenido restante tras el enmascaramiento tiene suficiente
     * información útil para enviarlo al LLM (heurística: longitud sin placeholders
     * ni stopwords comunes menor que min-meaningful-chars).
     */
    private boolean isMeaningfulContentTooShort(String masked) {
        // Eliminar placeholders y espacios para medir contenido real restante
        String stripped = masked
                .replaceAll("<[A-Z_]+>", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return stripped.length() < minMeaningfulChars;
    }
}