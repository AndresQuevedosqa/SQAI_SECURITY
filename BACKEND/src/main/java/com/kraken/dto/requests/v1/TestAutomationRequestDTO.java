package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import com.kraken.models.TestAutomation.TestAutomationType;

public record TestAutomationRequestDTO(
    @NotBlank(message = "Name is required")
    @Size(max = 255, message = "Name must be less than 255 characters")
    String featureName,
    
    @NotBlank(message = "Title is required")
    @Size(max = 255, message = "Title must be less than 255 characters")
    String title,
    
    TestAutomationType type,
    
    // Campos para features
    String content,
    String prompt,
    String existingFeature
) {}
