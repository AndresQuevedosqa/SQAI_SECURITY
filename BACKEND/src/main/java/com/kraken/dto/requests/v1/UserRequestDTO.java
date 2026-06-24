package com.kraken.dto.requests.v1;

import lombok.Data;

import jakarta.validation.constraints.*;

/**
 * DTO de solicitud para la creación de usuarios dentro del sistema.
 * Este DTO se utiliza en operaciones de creación de usuarios, asegurando que los datos enviados cumplan con las validaciones básicas de formato y longitud,
 * y que cada usuario tenga un rol asignado dentro del sistema.
 */
@Data
public class UserRequestDTO {
    @NotBlank @Size(min = 3, max = 50)
    private String username;

    @NotBlank @Email
    private String email;

    @NotBlank @Size(min = 6, max = 100)
    private String password;

    @NotBlank(message = "Role ID is required")
    private String roleId;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getRoleId() {
        return roleId;
    }

    public void setRoleId(String roleId) {
        this.roleId = roleId;
    }
}