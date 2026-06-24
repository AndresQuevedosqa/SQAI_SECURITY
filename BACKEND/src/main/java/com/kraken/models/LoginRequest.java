/**
 * Clase que representa la solicitud de inicio de sesión en el sistema.
 * Esta clase funciona como un DTO (Data Transfer Object) para transportar la información de login desde el cliente hacia el backend, donde será
 * validada contra los registros existentes.
 */

package com.kraken.models;

public class LoginRequest {
    private String username;
    private String email;
    private String password;

    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
