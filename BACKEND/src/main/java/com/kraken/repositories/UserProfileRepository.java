package com.kraken.repositories;

import com.kraken.models.User;
import com.kraken.models.UserProfile;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
/**
 * Este repositorio facilita la gestión de perfiles de usuario, permitiendo consultas específicas por identificador o entidad de usuario, así como validaciones de existencia.
 */

@Repository
public interface UserProfileRepository extends JpaRepository<UserProfile, String> {
    Optional<UserProfile> findByUserId(String userId);
    Optional<UserProfile> findByUser(User user);
    boolean existsByUser(User user);
}