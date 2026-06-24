package com.kraken.dto.requests.v1;

import lombok.Data;
import jakarta.validation.constraints.*;

/**
 * DTO de solicitud para la gestión de permisos dentro del sistema.
 * Se utiliza en operaciones de creación o actualización de permisos,
 */
@Data
public class PermissionRequestDTO {
    @NotBlank @Size(min = 3, max = 50)
    private String code;

    @NotBlank @Size(min = 3, max = 100)
    private String name;

    @Size(max = 255)
    private String description;
}