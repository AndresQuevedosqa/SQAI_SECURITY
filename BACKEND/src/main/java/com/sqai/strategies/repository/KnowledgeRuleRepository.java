package com.sqai.strategies.repository;

import com.sqai.strategies.entity.KnowledgeRule;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface KnowledgeRuleRepository extends JpaRepository<KnowledgeRule, Long> {

    /**
     * B-26: filtros opcionales por jerarquía org y status. DA-02: sin filtro por created_by.
     */
    @Query("SELECT r FROM KnowledgeRule r WHERE r.orgId = :orgId " +
           "AND (:clientId IS NULL OR r.clientId = :clientId) " +
           "AND (:productId IS NULL OR r.productId = :productId) " +
           "AND (:moduleId IS NULL OR r.moduleId = :moduleId) " +
           "AND (:status IS NULL OR r.status = :status)")
    Page<KnowledgeRule> findByFilters(
        @Param("orgId")     Long orgId,
        @Param("clientId")  Long clientId,
        @Param("productId") Long productId,
        @Param("moduleId")  Long moduleId,
        @Param("status")    String status,
        Pageable pageable
    );

    /**
     * B-29: busca reglas cuyo campo chunkIds (texto) contiene el chunkId dado, restringidas a la org.
     * Evita marcar como INCONSISTENT reglas de otras organizaciones.
     */
    @Query("SELECT r FROM KnowledgeRule r WHERE r.orgId = :orgId AND r.chunkIds LIKE %:chunkId%")
    List<KnowledgeRule> findByChunkIdsContaining(@Param("chunkId") String chunkId, @Param("orgId") Long orgId);

    /**
     * Retorna todas las reglas activas aplicables al contexto del análisis usando jerarquía inclusiva.
     * Aplican: reglas de org, de ese client, de ese product y de ese module.
     * Si clientId/productId/moduleId es null, solo aplican los niveles superiores.
     */
    @Query("SELECT r FROM KnowledgeRule r WHERE r.orgId = :orgId AND r.status = 'ACTIVE' " +
           "AND (" +
           "  (r.clientId IS NULL AND r.productId IS NULL AND r.moduleId IS NULL)" +
           "  OR (:clientId IS NOT NULL AND r.clientId = :clientId AND r.productId IS NULL AND r.moduleId IS NULL)" +
           "  OR (:productId IS NOT NULL AND r.clientId = :clientId AND r.productId = :productId AND r.moduleId IS NULL)" +
           "  OR (:moduleId IS NOT NULL AND r.clientId = :clientId AND r.productId = :productId AND r.moduleId = :moduleId)" +
           ")")
    List<KnowledgeRule> findActiveByOrgAndContext(
        @Param("orgId")     Long orgId,
        @Param("clientId")  Long clientId,
        @Param("productId") Long productId,
        @Param("moduleId")  Long moduleId
    );

    /**
     * Devuelve los orgIds Long distintos asociados a un conjunto de usuarios (createdBy).
     * Permite resolver el orgId numérico a partir de los Long user IDs del contexto FEAT-10.
     */
    @Query("SELECT DISTINCT r.orgId FROM KnowledgeRule r WHERE r.createdBy IN :userIds")
    List<Long> findOrgIdsByCreatedByIn(@Param("userIds") List<Long> userIds);
}
