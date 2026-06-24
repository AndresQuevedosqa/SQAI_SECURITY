package com.kraken.dto.requests.v1;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * DTO de solicitud para la gestión de organizaciones dentro del sistema.
 * Se utiliza en operaciones de creación o actualización de organizaciones,
 */
@Data
@lombok.Builder
@lombok.NoArgsConstructor
@lombok.AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class OrganizationRequestDTO {

    @NotBlank(message = "Organization name is required")
    @Size(max = 100, message = "Name must be less than 100 characters")
    private String name;

    @Size(max = 100, message = "Slug must be less than 100 characters")
    private String slug;

    @Size(max = 255, message = "Description must be less than 255 characters")
    private String description;

    private boolean active;
}