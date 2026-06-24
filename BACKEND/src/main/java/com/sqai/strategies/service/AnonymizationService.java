package com.sqai.strategies.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.*;
import java.util.regex.Pattern;

/**
 * B-15 — Servicio de anonimización de datos sensibles y críticos.
 * Detecta y reemplaza patrones sensibles usando regex y diccionarios configurables.
 */
@Service
public class AnonymizationService {

    // Regex patterns
    private static final Pattern PERSON_NAME_PATTERN = Pattern.compile("[A-ZÁÉÍÓÚÑ][a-záéíóúñ]+( [A-ZÁÉÍÓÚÑ][a-záéíóúñ]+)+");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}");
    // Alphanumeric alternative requires ≥1 digit to avoid matching replacement placeholders like PERSONA, EMAIL
    private static final Pattern ID_PATTERN = Pattern.compile("\\b(\\d{8,10}|(?=[A-Z0-9]*[0-9])[A-Z0-9]{6,12})\\b");
    private static final Pattern ACCOUNT_PATTERN = Pattern.compile("\\b\\d{6,20}\\b");
    private static final Pattern FINANCIAL_PATTERN = Pattern.compile("\\b(?:\\d[ \\-]*?){13,16}\\b");

    // Diccionarios
    private final Set<String> companyDict;
    private final Set<String> serviceDict;

    public AnonymizationService(
            @Value("classpath:anonymization/company_dict.txt") Resource companyDictResource,
            @Value("classpath:anonymization/service_dict.txt") Resource serviceDictResource
    ) throws IOException {
        this.companyDict = loadDictionary(companyDictResource);
        this.serviceDict = loadDictionary(serviceDictResource);
    }

    private Set<String> loadDictionary(Resource resource) throws IOException {
        Set<String> dict = new HashSet<>();
        if (resource.exists()) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(resource.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    dict.add(line.trim().toLowerCase());
                }
            }
        }
        return dict;
    }

    public AnonymizationResult anonymize(String input) {
        if (input == null || input.isBlank()) {
            return AnonymizationResult.empty();
        }
        String result = input;
        Map<String, Integer> counts = new HashMap<>();

        // Excluir Jira/GitHub
        if (result.contains("jira.") || result.contains("github.com")) {
            return new AnonymizationResult(result, Map.of("EXCLUDED", 1));
        }

        // [PERSONA]
        result = PERSON_NAME_PATTERN.matcher(result).replaceAll(match -> {
            counts.merge("PERSONA", 1, Integer::sum);
            return "[PERSONA]";
        });
        // [EMAIL]
        result = EMAIL_PATTERN.matcher(result).replaceAll(match -> {
            counts.merge("EMAIL", 1, Integer::sum);
            return "[EMAIL]";
        });
        // [NUMERO_CUENTA] — must run before [ID_PERSONAL] so digit-only sequences aren't consumed by ID_PATTERN first
        result = ACCOUNT_PATTERN.matcher(result).replaceAll(match -> {
            counts.merge("NUMERO_CUENTA", 1, Integer::sum);
            return "[NUMERO_CUENTA]";
        });
        // [ID_PERSONAL]
        result = ID_PATTERN.matcher(result).replaceAll(match -> {
            counts.merge("ID_PERSONAL", 1, Integer::sum);
            return "[ID_PERSONAL]";
        });
        // [DATO_FINANCIERO]
        result = FINANCIAL_PATTERN.matcher(result).replaceAll(match -> {
            counts.merge("DATO_FINANCIERO", 1, Integer::sum);
            return "[DATO_FINANCIERO]";
        });
        // [EMPRESA]
        for (String company : companyDict) {
            if (result.toLowerCase().contains(company)) {
                result = result.replaceAll("(?i)" + Pattern.quote(company), "[EMPRESA]");
                counts.merge("EMPRESA", 1, Integer::sum);
            }
        }
        // [SERVICIO_INTERNO]
        for (String service : serviceDict) {
            if (result.toLowerCase().contains(service)) {
                result = result.replaceAll("(?i)" + Pattern.quote(service), "[SERVICIO_INTERNO]");
                counts.merge("SERVICIO_INTERNO", 1, Integer::sum);
            }
        }
        return new AnonymizationResult(result, counts);
    }

    public record AnonymizationResult(String anonymizedText, Map<String, Integer> counts) {
        public static AnonymizationResult empty() {
            return new AnonymizationResult("", Collections.emptyMap());
        }
    }
}
