package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateSecretDto {
    
    private String alias;
    private String secretValue;
    private String description;
    private String secretType; // API_KEY, PASSWORD, TOKEN, etc.
    private LocalDateTime expiresAt;
}
