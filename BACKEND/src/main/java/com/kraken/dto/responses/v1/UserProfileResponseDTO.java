package com.kraken.dto.responses.v1;

import lombok.Data;
import lombok.Builder;
import java.time.LocalDateTime;
/**
 * DTO de respuesta que representa el perfil de un usuario dentro del sistema.
 * Da operaciones de consulta para devolver información completa sobre el perfil de un usuario, incluyendo sus datos personales, organización,
 * aplicación asociada, rol y trazabilidad temporal.
 */

@Data
@Builder
public class UserProfileResponseDTO {
        public static UserProfileResponseDTOBuilder builder() {
            return new UserProfileResponseDTOBuilder();
        }
    private String firstName;
    private String lastName;
    private String profilePictureUrl;
    private LocalDateTime updatedAt;
    private String username;
    private String email;
    private Organization organization;
    private Application application;
    private String roleId;
    private String roleName;

    @Data
    @Builder
    public static class Organization {
                public static OrganizationBuilder builder() {
                    return new OrganizationBuilder();
                }
        private String organizationID;
        private String organizationName;
        private boolean organizationActive;
    }
    @Data
    @Builder
    public static class Application {
                public static ApplicationBuilder builder() {
                    return new ApplicationBuilder();
                }
        private String applicationID;
        private String applicationName;
    }
}
