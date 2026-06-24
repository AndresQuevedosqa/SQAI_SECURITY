package com.kraken.repositories;

import com.kraken.models.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRoleRepository extends JpaRepository<UserRole, String> {
    
    /**
     * Encuentra todos los roles de un usuario específico
     */
    List<UserRole> findByUserId(String userId);
    
    /**
     * Encuentra todos los usuarios con un rol específico
     */
    List<UserRole> findByRoleId(String roleId);
    
    /**
     * Cuenta cuántos usuarios tienen un rol específico (excluyendo eliminados)
     */
    @Query("SELECT COUNT(ur) FROM UserRole ur WHERE ur.role.id = :roleId AND ur.deletedAt IS NULL")
    long countByRoleId(@Param("roleId") String roleId);
    
    /**
     * Verifica si un usuario tiene un rol específico
     */
    boolean existsByUserIdAndRoleId(String userId, String roleId);
    
    /**
     * Encuentra una relación usuario-rol específica
     */
    Optional<UserRole> findByUserIdAndRoleId(String userId, String roleId);
    
    /**
     * Encuentra roles de usuario activos (no eliminados)
     */
    @Query("SELECT ur FROM UserRole ur WHERE ur.user.id = :userId AND ur.deletedAt IS NULL")
    List<UserRole> findActiveByUserId(@Param("userId") String userId);
    
    /**
     * Encuentra usuarios con rol activos (no eliminados)
     */
    @Query("SELECT ur FROM UserRole ur WHERE ur.role.id = :roleId AND ur.deletedAt IS NULL")
    List<UserRole> findActiveByRoleId(@Param("roleId") String roleId);
    
    /**
     * Elimina (soft delete) una relación usuario-rol específica
     */
    @Query("UPDATE UserRole ur SET ur.deletedAt = CURRENT_TIMESTAMP WHERE ur.user.id = :userId AND ur.role.id = :roleId AND ur.deletedAt IS NULL")
    void softDeleteByUserIdAndRoleId(@Param("userId") String userId, @Param("roleId") String roleId);
    
    /**
     * Elimina permanentemente una relación usuario-rol
     */
    void deleteByUserIdAndRoleId(String userId, String roleId);
    
    /**
     * Encuentra todas las relaciones eliminadas
     */
    @Query("SELECT ur FROM UserRole ur WHERE ur.deletedAt IS NOT NULL")
    List<UserRole> findDeleted();
    
    /**
     * Restaura una relación usuario-rol eliminada
     */
    @Query("UPDATE UserRole ur SET ur.deletedAt = NULL WHERE ur.user.id = :userId AND ur.role.id = :roleId AND ur.deletedAt IS NOT NULL")
    void restoreByUserIdAndRoleId(@Param("userId") String userId, @Param("roleId") String roleId);
}
