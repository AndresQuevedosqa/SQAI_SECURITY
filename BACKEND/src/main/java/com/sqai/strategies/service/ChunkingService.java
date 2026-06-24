package com.sqai.strategies.service;

import java.util.List;

public interface ChunkingService {
    /**
     * Divide el texto en chunks de tamaño máximo, preservando oraciones y evitando cortes en palabras.
     * @param text Texto de entrada
     * @param maxChunkSize Tamaño máximo de chunk
     * @param overlap Número de caracteres de solapamiento entre chunks
     * @return Lista de chunks de texto
     */
    List<String> chunkText(String text, int maxChunkSize, int overlap);
}
