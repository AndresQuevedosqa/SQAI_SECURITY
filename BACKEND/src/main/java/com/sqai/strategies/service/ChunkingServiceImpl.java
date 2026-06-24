package com.sqai.strategies.service;


import org.springframework.stereotype.Service;
import java.util.Collections;
import java.util.List;

@Service
public class ChunkingServiceImpl implements ChunkingService {
    @Override
    public List<String> chunkText(String text, int maxChunkSize, int overlap) {
        if (text == null || text.isEmpty() || maxChunkSize <= 0) {
            return Collections.emptyList();
        }

        // Separar por oraciones usando regex simple (puntos, signos de exclamación/interrogación)
        String[] sentences = text.split("(?<=[.!?])\\s+");
        List<String> chunks = new java.util.ArrayList<>();
        StringBuilder currentChunk = new StringBuilder();
        for (String sentence : sentences) {
            String trimmedSentence = sentence.trim();
            // Si el chunk vacío, solo agrega la oración
            if (currentChunk.length() == 0) {
                currentChunk.append(trimmedSentence);
                continue;
            }
            // Si agregar la oración cabe en el chunk, la agregamos
            if (currentChunk.length() + 1 + trimmedSentence.length() <= maxChunkSize) {
                currentChunk.append(" ").append(trimmedSentence);
            } else {
                // Si no cabe, agregamos el chunk actual a la lista
                chunks.add(currentChunk.toString().trim());
                // Aplicar solapamiento
                if (overlap > 0 && currentChunk.length() > overlap) {
                    String chunkStr = currentChunk.toString();
                    int start = Math.max(0, chunkStr.length() - overlap);
                    currentChunk = new StringBuilder(chunkStr.substring(start));
                    // Si el solapamiento no termina con espacio, agregamos uno
                    if (currentChunk.length() > 0 && currentChunk.charAt(currentChunk.length() - 1) != ' ') {
                        currentChunk.append(' ');
                    }
                    currentChunk.append(trimmedSentence);
                } else {
                    currentChunk = new StringBuilder(trimmedSentence);
                }
            }
        }
        // Agregar el último chunk si hay contenido
        if (currentChunk.length() > 0) {
            chunks.add(currentChunk.toString().trim());
        }
        return chunks;
    }
}
