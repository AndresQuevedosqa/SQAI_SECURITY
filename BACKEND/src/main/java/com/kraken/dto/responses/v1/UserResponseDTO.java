package com.kraken.dto.responses.v1;

import lombok.Data;
import lombok.Builder;
import java.time.LocalDateTime;
import java.util.Set;
import java.util.List;
/**
 * DTO de respuesta que representa la información detallada de un usuario dentro del sistema.
 * Consulta para devolver información completa sobre los usuarios registrados en el sistema, incluyendo sus datos de cuenta,
 * roles asignados y perfil asociado.
 */

@Data
@Builder
public class UserResponseDTO {
        public static UserResponseDTOBuilder builder() {
            return new UserResponseDTOBuilder();
        }
    private String id;
    private String username;
    private String email;
    private boolean accountVerified;
    private boolean active;
    private LocalDateTime createdAt;
    private Set<String> roles;
    private UserProfileDTO profile;
    private List<String> organizations;
    
    @Data
    @Builder
    public static class UserProfileDTO {
                public static UserProfileDTOBuilder builder() {
                    return new UserProfileDTOBuilder();
                }
        private String firstName;
        private String lastName;
        private String profilePictureUrl;
    }
    
}