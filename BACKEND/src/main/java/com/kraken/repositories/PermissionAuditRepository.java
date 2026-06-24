package com.kraken.repositories;

import com.kraken.models.PermissionAudit;
import com.kraken.models.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
/**
 * Este repositorio facilita la gestión y análisis de auditorías de permisos, permitiendo consultas específicas por usuario, nombre de permiso, rango de fechas
 * y conteo de acciones denegadas, aprovechando las capacidades de Spring Data JPA para consultas automáticas y personalizadas.
 */

@Repository
public interface PermissionAuditRepository extends JpaRepository<PermissionAudit, String> {
    
    Page<PermissionAudit> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);
    
    Page<PermissionAudit> findByPermissionNameOrderByCreatedAtDesc(String permissionName, Pageable pageable);
    
    @Query("SELECT pa FROM PermissionAudit pa WHERE pa.createdAt BETWEEN ?1 AND ?2 ORDER BY pa.createdAt DESC")
    Page<PermissionAudit> findByCreatedAtBetween(LocalDateTime start, LocalDateTime end, Pageable pageable);
    
    long countByUserAndCreatedAtAfter(User user, LocalDateTime date);
    
    @Query("SELECT COUNT(pa) FROM PermissionAudit pa WHERE pa.action = 'DENIED' AND pa.createdAt > ?1")
    long countDeniedPermissionsAfter(LocalDateTime date);
}