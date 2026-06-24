package com.kraken.repositories;

import com.kraken.models.UserSession;
import com.kraken.models.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
/**
 * Este repositorio facilita la gestión de sesiones de usuario, incluyendo validaciones de actividad, desactivación masiva de sesiones y conteo de sesiones vigentes.
 * Aprovecha las capacidades de Spring Data JPA para consultas automáticas y personalizadas.
 */

@Repository
public interface UserSessionRepository extends JpaRepository<UserSession, String> {
    
    List<UserSession> findByUserAndIsActiveTrueAndExpiresAtAfter(User user, LocalDateTime now);
    
    Optional<UserSession> findByTokenHashAndIsActiveTrueAndExpiresAtAfter(String tokenHash, LocalDateTime now);
    
    @Modifying
    @Query("UPDATE UserSession s SET s.isActive = false WHERE s.user = ?1")
    void deactivateAllUserSessions(User user);
    
    @Modifying
    @Query("UPDATE UserSession s SET s.isActive = false WHERE s.expiresAt < ?1")
    void deactivateExpiredSessions(LocalDateTime now);
    
    long countByUserAndIsActiveTrueAndExpiresAtAfter(User user, LocalDateTime now);
}