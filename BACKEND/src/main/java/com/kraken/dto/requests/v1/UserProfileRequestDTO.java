package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.Size;
import lombok.Data;

/**
 * DTO de solicitud para la gestión del perfil de usuario dentro del sistema.
 * Este DTO se utiliza en operaciones de actualización del perfil de usuario, permitiendo modificar datos personales básicos como nombre, apellido e imagen de perfil.
 */
@Data
public class UserProfileRequestDTO {
    @Size(max = 100, message = "El nombre no puede exceder los 100 caracteres")
    private String firstName;

    @Size(max = 100, message = "El apellido no puede exceder los 100 caracteres")
    private String lastName;

    @Size(max = 16777215, message = "La imagen en base64 no puede exceder los 16 MB")
    private String profilePictureUrl;

    public String getFirstName() {
        return firstName;
    }
    public String getLastName() {
        return lastName;
    }
    public String getProfilePictureUrl() {
        return profilePictureUrl;
    }
}