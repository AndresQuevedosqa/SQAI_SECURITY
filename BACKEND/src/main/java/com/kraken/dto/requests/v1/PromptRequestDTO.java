/**
 * DTO de solicitud para la gestión de prompts dentro del sistema.
 * Se utiliza en operaciones de creación o actualización de prompts,
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import com.fasterxml.jackson.annotation.JsonProperty;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PromptRequestDTO {
        @NotBlank
        @Size(max = 255)
        private String name;

        @NotBlank
        private String description;

        private Boolean shared;

        @JsonProperty("library_application_id")
        private Long libraryApplicationId;

        private Integer master;
}

