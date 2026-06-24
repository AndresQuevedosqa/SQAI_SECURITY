package com.sqai.krakenassistant.resolver;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;
import java.util.List;

/**
 * Traduce bidireccional mente entre el UUID público (public_id CHAR(36))
 * y el BIGINT interno (id) de test_case (D-T-J).
 *
 * Usa native queries porque el @Id de TestCase es random_id (String),
 * no el id BIGINT del DB. Modificar la entidad existente supone riesgo
 * de rotura — se aísla la traducción aquí (lección #3 FEAT-14).
 */
@Component
public class UuidIdResolver {

    @PersistenceContext
    private EntityManager em;

    /**
     * Resuelve un UUID público al id BIGINT interno, verificando que el caso
     * pertenezca a la organización dada (vía user_organizations).
     *
     * @return id BIGINT interno, o null si no existe o pertenece a otra org.
     */
    public Long resolveTestCase(String publicId, String orgId) {
        if (publicId == null || publicId.isBlank() || orgId == null) return null;

        @SuppressWarnings("unchecked")
        List<Object> results = em.createNativeQuery(
                "SELECT tc.id FROM test_case tc " +
                "JOIN users u ON u.id = tc.created_by " +
                "JOIN user_organizations uo ON uo.user_id = u.id " +
                "WHERE tc.public_id = :publicId " +
                "  AND uo.organization_id = :orgId " +
                "  AND uo.deleted_at IS NULL " +
                "  AND tc.deleted_at IS NULL " +
                "LIMIT 1"
        )
        .setParameter("publicId", publicId)
        .setParameter("orgId", orgId)
        .getResultList();

        if (results.isEmpty()) return null;
        return ((Number) results.get(0)).longValue();
    }

    /**
     * Traduce el id BIGINT interno al UUID público (public_id).
     *
     * @return UUID string, o null si el caso no existe o fue eliminado.
     */
    public String toPublic(Long internalId) {
        if (internalId == null) return null;

        @SuppressWarnings("unchecked")
        List<String> results = em.createNativeQuery(
                "SELECT tc.public_id FROM test_case tc " +
                "WHERE tc.id = :id AND tc.deleted_at IS NULL LIMIT 1"
        )
        .setParameter("id", internalId)
        .getResultList();

        return results.isEmpty() ? null : results.get(0);
    }
}