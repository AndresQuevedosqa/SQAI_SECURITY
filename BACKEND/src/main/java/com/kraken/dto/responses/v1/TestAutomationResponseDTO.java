package com.kraken.dto.responses.v1;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record TestAutomationResponseDTO(
    String id,
    String name,
    String title,
    String type,
    String userId,
    String libraryViewId,
    LocalDateTime createdAt,
    LocalDateTime updatedAt,
    
    // Para ejecución de tests
    Integer passed,
    Integer failed,
    Integer total,
    
    // Para features
    String featureTitle,
    String scenarioTitle,
    List<StepDefinitionDTO> steps,
    Map<String, String> chatResponse,
    String logs
) {
    public record StepDefinitionDTO(
        String type,
        String description
    ) {}
}
