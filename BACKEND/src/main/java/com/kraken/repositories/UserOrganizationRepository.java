package com.kraken.repositories;

import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
/**
 * Este repositorio facilita la gestión de relaciones entre usuarios y organizaciones, incluyendo validaciones de existencia, asignación de organización predeterminada,
 * borrado lógico y eliminación masiva. Aprovecha las capacidades de Spring Data JPA para consultas automáticas y personalizadas.
 */

@Repository
public interface UserOrganizationRepository extends JpaRepository<UserOrganization, String> {

    List<UserOrganization> findByUserAndDeletedAtIsNull(User user);
    
    List<UserOrganization> findByOrganizationAndDeletedAtIsNull(Organization organization);
    
    Optional<UserOrganization> findByUserAndOrganizationAndDeletedAtIsNull(User user, Organization organization);
    
    Optional<UserOrganization> findByUserAndIsDefaultTrueAndDeletedAtIsNull(User user);
    
    boolean existsByUserAndOrganizationAndDeletedAtIsNull(User user, Organization organization);
    
    @Modifying
    @Query("UPDATE UserOrganization uo SET uo.isDefault = false WHERE uo.user = ?1 AND uo.isDefault = true")
    void clearDefaultOrganization(User user);
    
    @Modifying
    @Query("UPDATE UserOrganization uo SET uo.deletedAt = CURRENT_TIMESTAMP WHERE uo.user = ?1 AND uo.organization = ?2")
    void softDeleteByUserAndOrganization(User user, Organization organization);

    @Modifying
    @Query("DELETE FROM UserOrganization uo WHERE uo.user = :user")
    void deleteByUser(@Param("user") User user);
    
    @Modifying
    @Query("UPDATE UserOrganization uo SET uo.isDefault = (uo.organization.id = :defaultOrgId) " +
           "WHERE uo.user.id = :userId AND uo.deletedAt IS NULL")
    void ensureSingleDefaultOrganization(@Param("userId") String userId, 
                                       @Param("defaultOrgId") String defaultOrgId);
}