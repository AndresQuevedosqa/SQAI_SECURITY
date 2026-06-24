package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record KnowledgeBaseEmbeddingSyncRequestDTO(
        @NotEmpty(message = "La lista de IDs no puede estar vacía")
        List<Long> ids
) {}
