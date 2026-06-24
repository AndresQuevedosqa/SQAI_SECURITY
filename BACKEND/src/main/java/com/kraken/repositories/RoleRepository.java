package com.kraken.repositories;

import com.kraken.models.Role;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.util.Optional;
import java.util.List;

@Repository
public interface RoleRepository extends JpaRepository<Role, String> {
    
    /**
     * Busca un rol por su nombre
     * @param name Nombre del rol (ej. "ROLE_ADMIN")
     * @return Optional con el rol si existe
     */
    Optional<Role> findByName(String name);
    
    /**
     * Verifica si existe un rol con el nombre especificado
     * @param name Nombre del rol a verificar
     * @return true si existe, false si no
     */
    boolean existsByName(String name);

    /**
     * Busca un rol por su nombre excluyendo un ID específico
     * Útil para validaciones durante actualización
     */
    @Query("SELECT COUNT(r) > 0 FROM Role r WHERE r.name = :name AND r.id != :excludeId")
    boolean existsByNameExcludingId(@Param("name") String name, @Param("excludeId") String excludeId);

    /**
     * Busca roles que contengan un permiso específico
     */
    @Query("SELECT r FROM Role r JOIN r.permissions p WHERE p.code = :permissionCode")
    java.util.List<Role> findRolesWithPermission(@Param("permissionCode") String permissionCode);

     @Query("SELECT r FROM Role r LEFT JOIN FETCH r.permissions")
    List<Role> findAllWithPermissions();
    
    @Query("SELECT r FROM Role r LEFT JOIN FETCH r.permissions WHERE r.id = :id")
    Optional<Role> findByIdWithPermissions(String id);
}