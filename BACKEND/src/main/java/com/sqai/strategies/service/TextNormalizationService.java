package com.sqai.strategies.service;

public interface TextNormalizationService {
    /**
     * Normaliza el texto: minúsculas, elimina tildes, espacios extra, caracteres especiales y saltos de línea.
     * @param text Texto de entrada
     * @return Texto normalizado
     */
    String normalize(String text);
}
