package com.kraken.repositories;

import com.kraken.models.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import java.util.Optional;
/**
 * Este repositorio facilita la gestión de usuarios de manera estructurada, permitiendo consultas específicas por correo, nombre de usuario o identificador,
 * validaciones de existencia y carga de roles y permisos asociados. Aprovecha las capacidades de Spring Data JPA para consultas automáticas y personalizadas.
 */

@Repository
public interface UserRepository extends JpaRepository<User, String> {

       interface TokenVersionProjection {
              Integer getTokenVersion();
       }
    
    Optional<User> findByEmail(String email);
    Optional<User> findByUsername(String username);
    boolean existsByEmail(String email);
    boolean existsByUsername(String username);

       @Query("SELECT u.tokenVersion AS tokenVersion FROM User u WHERE u.email = :email")
       Optional<TokenVersionProjection> findTokenVersionByEmail(@Param("email") String email);
    
    // Métodos nuevos que cargan roles y permisos
    @Query("SELECT u FROM User u LEFT JOIN FETCH u.roles r LEFT JOIN FETCH r.permissions WHERE u.email = :email")
    Optional<User> findByEmailWithRoles(@Param("email") String email);

    @Query("SELECT DISTINCT u FROM User u " +
           "LEFT JOIN FETCH u.roles r " +
           "LEFT JOIN FETCH r.permissions " +
           "LEFT JOIN FETCH u.profile p " +
           "LEFT JOIN FETCH p.application " +
           "LEFT JOIN FETCH u.organizations o " +
           "LEFT JOIN FETCH o.organization " +
           "WHERE u.email = :email")
    Optional<User> findByEmailWithSecurityContext(@Param("email") String email);
    
    @Query("SELECT u FROM User u LEFT JOIN FETCH u.roles r LEFT JOIN FETCH r.permissions WHERE u.username = :username")
    Optional<User> findByUsernameWithRoles(@Param("username") String username);
    
    @Query("SELECT u FROM User u LEFT JOIN FETCH u.roles r LEFT JOIN FETCH r.permissions WHERE u.id = :id")
    Optional<User> findByIdWithRoles(@Param("id") String id);

    // Método para obtener todos los usuarios con sus organizaciones, perfiles y roles
    @Query("SELECT DISTINCT u FROM User u " +
           "LEFT JOIN FETCH u.roles r " +
           "LEFT JOIN FETCH u.profile p " +
           "LEFT JOIN FETCH u.organizations o " +
           "LEFT JOIN FETCH o.organization")
    List<User> findAllWithProfileAndOrganizations();

    // Método optimizado para getAllUsers - sin cargar permissions
    @Query("SELECT DISTINCT u FROM User u " +
           "LEFT JOIN FETCH u.roles r " +
           "LEFT JOIN FETCH u.profile p " +
           "LEFT JOIN FETCH u.organizations o " +
           "LEFT JOIN FETCH o.organization")
    List<User> findAllUsersOptimized();

     Optional<User> findByIdAndDeletedAtIsNull(String id);
    
    Optional<User> findByEmailAndDeletedAtIsNull(String email);
    
    Optional<User> findByUsernameAndDeletedAtIsNull(String username);

    // Método para filtrar usuarios con parámetros opcionales
    @Query("SELECT DISTINCT u FROM User u " +
           "LEFT JOIN FETCH u.roles r " +
           "LEFT JOIN FETCH r.permissions " +
           "LEFT JOIN FETCH u.profile p " +
           "LEFT JOIN FETCH u.organizations o " +
           "LEFT JOIN FETCH o.organization " +
           "WHERE u.deletedAt IS NULL " +
           "AND (:word IS NULL OR LOWER(u.username) LIKE LOWER(CONCAT('%', :word, '%')) " +
           "     OR LOWER(u.email) LIKE LOWER(CONCAT('%', :word, '%'))) " +
           "AND (:active IS NULL OR u.active = :active) " +
           "AND (:roleId IS NULL OR EXISTS (SELECT 1 FROM u.roles ur WHERE UPPER(ur.name) = UPPER(:roleId)))")
    List<User> findUsersWithFilters(@Param("word") String word, 
                                   @Param("active") Boolean active, 
                                   @Param("roleId") String roleId);

    // Método optimizado para filtrar usuarios - sin cargar permissions
    @Query("SELECT DISTINCT u FROM User u " +
           "LEFT JOIN FETCH u.roles r " +
           "LEFT JOIN FETCH u.profile p " +
           "LEFT JOIN FETCH u.organizations o " +
           "LEFT JOIN FETCH o.organization " +
           "WHERE u.deletedAt IS NULL " +
           "AND (:word IS NULL OR LOWER(u.username) LIKE LOWER(CONCAT('%', :word, '%')) " +
           "     OR LOWER(u.email) LIKE LOWER(CONCAT('%', :word, '%'))) " +
           "AND (:active IS NULL OR u.active = :active) " +
           "AND (:roleId IS NULL OR EXISTS (SELECT 1 FROM u.roles ur WHERE UPPER(ur.name) = UPPER(:roleId)))")
    List<User> findUsersWithFiltersOptimized(@Param("word") String word, 
                                             @Param("active") Boolean active, 
                                             @Param("roleId") String roleId);

       @Query("""
              SELECT DISTINCT u
              FROM User u
              JOIN u.organizations uo
              JOIN u.roles r
              WHERE u.deletedAt IS NULL
                AND uo.deletedAt IS NULL
                AND uo.organization.id = :organizationId
                AND UPPER(r.name) IN :roleNames
       """)
       List<User> findActiveByOrganizationIdAndRoleNames(
              @Param("organizationId") String organizationId,
              @Param("roleNames") Collection<String> roleNames
       );

    //Métodos de monitoreo de usuarios
    @Query("SELECT COALESCE(SUM(u.failedAttempts), 0) FROM User u")
    long sumFailedAttempts();
    long countByCreatedAtAfter(LocalDateTime date);
    long countByBlockedAtIsNotNull();
    List<User> findByBlockedAtIsNotNull();
}