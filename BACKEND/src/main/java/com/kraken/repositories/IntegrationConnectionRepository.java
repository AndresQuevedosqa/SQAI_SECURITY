package com.kraken.repositories;

import com.kraken.models.IntegrationConnection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

@Repository
public interface IntegrationConnectionRepository extends JpaRepository<IntegrationConnection, String> {

    List<IntegrationConnection> findByOrganizationIdOrderByCreatedAtDesc(String organizationId);

    List<IntegrationConnection> findByOrganizationIdAndStatus(String organizationId, String status);

    Optional<IntegrationConnection> findByIdAndOrganizationId(String id, String organizationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        select ic from IntegrationConnection ic
        where ic.organizationId = :organizationId
          and ic.provider = :provider
          and ic.environment = :environment
          and ic.status = 'enabled'
    """)
    Optional<IntegrationConnection> findActiveByOrgAndProviderAndEnvironmentForUpdate(
        @Param("organizationId") String organizationId,
        @Param("provider") String provider,
        @Param("environment") String environment
    );
}
