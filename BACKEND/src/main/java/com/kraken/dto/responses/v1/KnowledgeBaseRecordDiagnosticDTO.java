package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;

/**
 * DTO de diagnóstico para Knowledge Base que retorna datos sin aplicar reparación de mojibake.
 * Usado para investigar problemas con campos vacíos.
 */
public record KnowledgeBaseRecordDiagnosticDTO(
        Long id,
        String sector,
        String service,
        String flow,
        String title,
        String description,
        String detail,
        Boolean titleIsNull,
        Boolean detailIsNull,
        Integer titleLength,
        Integer detailLength,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
