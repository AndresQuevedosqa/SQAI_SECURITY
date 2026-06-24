package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record KnowledgeBaseApproveSyncRequestDTO(
        @NotEmpty List<Long> ids,
        String approvedBy
) {
}
