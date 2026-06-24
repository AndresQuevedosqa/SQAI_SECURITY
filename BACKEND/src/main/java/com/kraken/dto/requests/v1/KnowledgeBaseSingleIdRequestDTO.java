package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotNull;

public record KnowledgeBaseSingleIdRequestDTO(
        @NotNull(message = "El ID es obligatorio")
        Long id
) {
}