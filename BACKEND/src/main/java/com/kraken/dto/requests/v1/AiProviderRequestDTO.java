/**
 * DTO de solicitud para registrar o actualizar un proveedor de inteligencia artificial.
 * Este utiliza en operaciones de creación o actualización de proveedores de IA, asegurando que los datos enviados cumplan con las validaciones básicas.
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record AiProviderRequestDTO(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String description,
        Map<String, Object> parameters
) {}

