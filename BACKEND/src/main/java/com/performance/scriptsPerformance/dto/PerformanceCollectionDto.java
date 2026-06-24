package com.performance.scriptsPerformance.dto;

import com.performance.scriptsPerformance.entity.PerformanceScript;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DTO para la respuesta de detalle de una colección.
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class PerformanceCollectionDto {
    private String id;
    private String name;
    private String description;
    private Integer sortOrder;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime deletedAt;
    
    // Relaciones
    private List<PerformanceScript> scripts;
}
