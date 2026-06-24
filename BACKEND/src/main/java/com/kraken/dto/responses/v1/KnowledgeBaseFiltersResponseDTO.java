package com.kraken.dto.responses.v1;

import java.util.List;

public record KnowledgeBaseFiltersResponseDTO(
        List<String> sectores,
        List<String> servicios,
        List<String> flujos
) {
}
