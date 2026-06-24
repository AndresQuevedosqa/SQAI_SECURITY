package com.sqai.strategies.service;

/**
 * Servicio de generación de embeddings vectoriales para chunks de texto.
 * La implementación real llama a la API de OpenAI (text-embedding-ada-002 o similar).
 */
public interface EmbeddingService {
    /**
     * Genera el vector de embedding para el texto dado.
     * @param text Texto a vectorizar
     * @return Vector de dimensión 1536 (OpenAI ada-002)
     */
    float[] embed(String text);
}
