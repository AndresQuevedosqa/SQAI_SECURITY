package com.performance.scriptsPerformance.dto;

import com.performance.scriptsPerformance.entity.PerformanceSecretJpa;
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
public class PerformanceSecretDto {
    
    private String id;
    private String organizationId;
    private String alias;
    private String description;
    private LocalDateTime expiresAt;
    private LocalDateTime createdAt;
    private Boolean isExpired;
    private Boolean isExpiringSoon; // < 7 días
    
    public static PerformanceSecretDto fromEntity(PerformanceSecretJpa secret) {
        if (secret == null) {
            return null;
        }
        
        LocalDateTime now = LocalDateTime.now();
        boolean isExpired = secret.getExpiresAt() != null && secret.getExpiresAt().isBefore(now);
        boolean isExpiringSoon = secret.getExpiresAt() != null && 
                                 secret.getExpiresAt().isAfter(now) && 
                                 secret.getExpiresAt().isBefore(now.plusDays(7)) &&
                                 !isExpired;
        
        return PerformanceSecretDto.builder()
                .id(secret.getId())
                .organizationId(secret.getOrganizationId())
                .alias(secret.getAlias())
                .description(secret.getDescription())
                .expiresAt(secret.getExpiresAt())
                .createdAt(secret.getCreatedAt())
                .isExpired(isExpired)
                .isExpiringSoon(isExpiringSoon)
                .build();
    }
}
