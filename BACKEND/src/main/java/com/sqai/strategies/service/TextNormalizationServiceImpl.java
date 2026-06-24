package com.sqai.strategies.service;

public class TextNormalizationServiceImpl implements TextNormalizationService {
    @Override
    public String normalize(String text) {
        if (text == null) return null;
        // 1. Minúsculas
        String normalized = text.toLowerCase();
        // 2. Eliminar tildes y diacríticos
        normalized = java.text.Normalizer.normalize(normalized, java.text.Normalizer.Form.NFD)
            .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        // 3. Reemplazar saltos de línea y tabs por espacio
        normalized = normalized.replaceAll("[\n\r\t]+", " ");
        // 4. Eliminar caracteres especiales excepto letras, números y espacio
        normalized = normalized.replaceAll("[^a-z0-9áéíóúüñ ]", "");
        // 5. Reemplazar múltiples espacios por uno solo
        normalized = normalized.replaceAll(" +", " ").trim();
        return normalized;
    }
}
