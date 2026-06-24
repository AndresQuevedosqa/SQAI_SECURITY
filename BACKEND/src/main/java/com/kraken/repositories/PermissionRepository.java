package com.kraken.repositories;

import com.kraken.models.Permission;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PermissionRepository extends JpaRepository<Permission, String> {
    
    // Buscar por código (que existe en la entidad)
    Optional<Permission> findByCode(String code);
    
    // Buscar por nombre
    Optional<Permission> findByName(String name);
    
    // Verificar si existe por código
    boolean existsByCode(String code);
    
    // Verificar si existe por nombre
    boolean existsByName(String name);
    
    // Si necesitas buscar por módulo y tu entidad Permission tiene esa propiedad,
    // descomenta la siguiente línea:
    // List<Permission> findByModule(String module);
    
    // Alternativa: usar query personalizada si necesitas filtrar por algo específico
    @Query("SELECT p FROM Permission p WHERE p.code LIKE :pattern")
    List<Permission> findByCodePattern(@Param("pattern") String pattern);
    
    // Buscar permisos que contengan cierta palabra en el nombre
    @Query("SELECT p FROM Permission p WHERE LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    List<Permission> findByNameContaining(@Param("keyword") String keyword);
    
}