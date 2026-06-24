package com.kraken.models;

import lombok.*;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import jakarta.persistence.*;
/**
 * Entidad que representa un usuario dentro del sistema.
 * Métodos auxiliares:
 * <ul>
 *   <li>Verifica si el usuario pertenece a una organización activa.</li>
 *   <li>Obtiene la organización marcada como predeterminada para el usuario.</li>
 *   <li>Devuelve el nombre completo del usuario (nombre + apellido) si existe en el perfil,
 * </ul>
 * <p>
 */

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class User { 
        public static UserBuilder builder() {
            return new UserBuilder();
        }
    @Id
    @Column(columnDefinition = "CHAR(36)", updatable = false, nullable = false)
    private String id;


    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 100)
    private String email;


    @Column(name = "password", nullable = false)
    private String password;
        public String getId() { return id; }
        public void setId(String id) { this.id = id; }
        public String getUsername() { return username; }
        public void setUsername(String username) { this.username = username; }
        public String getEmail() { return email; }
        public void setEmail(String email) { this.email = email; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public int getTokenVersion() { return tokenVersion; }
        public void setTokenVersion(int tokenVersion) { this.tokenVersion = tokenVersion; }
        public boolean isAccountVerified() { return accountVerified; }
        public void setAccountVerified(boolean accountVerified) { this.accountVerified = accountVerified; }
        public boolean isActive() { return active; }
        public void setActive(boolean active) { this.active = active; }
        public LocalDateTime getLastLogin() { return lastLogin; }
        public void setLastLogin(LocalDateTime lastLogin) { this.lastLogin = lastLogin; }
        public LocalDateTime getCreatedAt() { return createdAt; }
        public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
        public LocalDateTime getUpdatedAt() { return updatedAt; }
        public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
        public LocalDateTime getDeletedAt() { return deletedAt; }
        public void setDeletedAt(LocalDateTime deletedAt) { this.deletedAt = deletedAt; }
        public int getFailedAttempts() { return failedAttempts; }
        public void setFailedAttempts(int failedAttempts) { this.failedAttempts = failedAttempts; }
        public LocalDateTime getBlockedAt() { return blockedAt; }
        public void setBlockedAt(LocalDateTime blockedAt) { this.blockedAt = blockedAt; }
        public LocalDateTime getBlockedUntil() { return blockedUntil; }
        public void setBlockedUntil(LocalDateTime blockedUntil) { this.blockedUntil = blockedUntil; }
        public UserProfile getProfile() { return profile; }
        public void setProfile(UserProfile profile) { this.profile = profile; }
        public Set<Role> getRoles() { return roles; }
        public void setRoles(Set<Role> roles) { this.roles = roles; }
        public Set<UserOrganization> getOrganizations() { return organizations; }
        public void setOrganizations(Set<UserOrganization> organizations) { this.organizations = organizations; }

    // Control de versión de token para invalidación inmediata
    @Column(name = "token_version", nullable = false)
    @Builder.Default
    private int tokenVersion = 0;

    @Column(name = "account_verified", nullable = false)
    @Builder.Default
    private boolean accountVerified = false;

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    @Column(name = "last_login")
    private LocalDateTime lastLogin;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @Column(name = "updated_at", nullable = false)
    @Builder.Default
    private LocalDateTime updatedAt = LocalDateTime.now();
    
    @Column(name = "deleted_at", nullable = true)
    private LocalDateTime deletedAt;

    @Column(name = "failed_attemps", nullable = false)
    @Builder.Default
    private int failedAttempts = 0; // contador de intentos fallidos

    @Column(name = "blocked_at")
    private LocalDateTime blockedAt; // fecha/hora en que se bloqueó

    @Column(name = "blocked_until")
    private LocalDateTime blockedUntil; // fecha/hora hasta la cual está bloqueado

    @OneToOne(mappedBy = "user", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private UserProfile profile;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "user_roles",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    @Builder.Default
    private Set<Role> roles = new HashSet<>();

    @OneToMany(mappedBy = "user", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private Set<UserOrganization> organizations = new HashSet<>();

    public boolean belongsToOrganization(Organization organization) {
        return this.organizations.stream()
                .anyMatch(userOrg -> 
                    userOrg.getOrganization().equals(organization) && 
                    userOrg.getDeletedAt() == null);
    }

    public Organization getDefaultOrganization() {
        return this.organizations.stream()
                .filter(UserOrganization::getIsDefault)
                .filter(userOrg -> userOrg.getDeletedAt() == null)
                .findFirst()
                .map(UserOrganization::getOrganization)
                .orElse(null);
    }

    public String getDisplayName() {
        if (this.profile != null) {
            String firstName = this.profile.getFirstName();
            String lastName = this.profile.getLastName();
            StringBuilder builder = new StringBuilder();
            if (firstName != null && !firstName.isBlank()) {
                builder.append(firstName.trim());
            }
            if (lastName != null && !lastName.isBlank()) {
                if (builder.length() > 0) {
                    builder.append(' ');
                }
                builder.append(lastName.trim());
            }
            String fullName = builder.toString();
            if (!fullName.isBlank()) {
                return fullName;
            }
        }
        if (this.username != null && !this.username.isBlank()) {
            return this.username;
        }
        return this.email;
    }

    public boolean hasRole(String roleName) {
        return this.roles.stream()
                .anyMatch(role -> role.getName().equalsIgnoreCase(roleName));
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedAt = LocalDateTime.now();
    }

    @PrePersist
    public void prePersist() {
        if (id == null) {
            id = UUID.randomUUID().toString();
        }
    }

}
