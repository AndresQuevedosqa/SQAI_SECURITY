package com.performance.scriptsPerformance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

/**
 * DTO para la creación de una colección.
 */
@Getter
@Setter
@AllArgsConstructor
@Builder
public class CreateCollectionDto {
    private String name;
    private String description;
    private Integer sortOrder;
}
