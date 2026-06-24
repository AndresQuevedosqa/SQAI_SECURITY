package com.kraken.dto.requests.v1;

import lombok.Data;
import jakarta.validation.constraints.*;

/**
 * DTO de solicitud para la actualización de usuarios dentro del sistema.
 * Se utiliza en operaciones de actualización de usuarios, permitiendo modificar datos básicos como nombre de usuario, correo electrónico, contraseña,
 * rol asignado y estado de actividad.
 */
@Data
public class UserUpdateRequestDTO {
    @Size(min = 3, max = 50)
    private String username;

    @Email
    private String email;

    @Size(min = 6, max = 100)
    private String password;

    private String roleId;

    private Boolean active;
}
