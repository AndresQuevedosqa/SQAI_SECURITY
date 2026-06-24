/**
 * DTO de solicitud para el cambio de contraseña de un usuario.
 * Este DTO trabaja en operaciones de actualización de credenciales, asegurando que las contraseñas cumplan con las validaciones mínimas de seguridad y consistencia.
 */
package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ChangePasswordRequestDTO {
    @NotBlank(message = "La contraseña actual es requerida")
    private String currentPassword;
    
    @NotBlank(message = "La nueva contraseña es requerida")
    @Size(min = 8, max = 100, message = "La contraseña debe tener entre 8 y 100 caracteres")
    private String newPassword;
    
    @NotBlank(message = "La confirmación de contraseña es requerida")
    private String confirmNewPassword;
}