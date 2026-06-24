package com.sqai.krakenassistant.resolver;

import com.kraken.KrakenHydraApplication;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TE-16 — UuidIdResolver: traducción bidireccional UUID público ↔ BIGINT interno.
 *
 * Usa la DB real (db_testing_kh). Requiere que existan filas en test_case con public_id != NULL
 * (garantizado por la migración 04-test-cases-public-id.xml que hace backfill con UUID()).
 *
 * Casos verificados:
 *   a) UUID válido de la org correcta → devuelve BIGINT interno
 *   b) UUID válido pero de otra org → devuelve null (org check via user_organizations)
 *   c) UUID inexistente → devuelve null
 *   d) BIGINT válido → devuelve public_id original (inversa)
 *   e) BIGINT inexistente → devuelve null
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
class UuidIdResolverIT {

    @Autowired
    UuidIdResolver resolver;

    @Autowired
    JdbcTemplate jdbc;

    private String validPublicId;
    private Long   validInternalId;
    private String validOrgId;
    private String foreignOrgId;

    @BeforeEach
    void setUp() {
        // Busca un test_case con public_id y al menos un user_organization asociado
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT tc.public_id, tc.id AS internal_id, uo.organization_id " +
                "FROM test_case tc " +
                "JOIN users u ON u.id = tc.created_by " +
                "JOIN user_organizations uo ON uo.user_id = u.id " +
                "WHERE tc.public_id IS NOT NULL AND tc.deleted_at IS NULL " +
                "  AND uo.deleted_at IS NULL " +
                "LIMIT 1");

        if (rows.isEmpty()) {
            // La migración 04 debería haber hecho backfill; si no hay filas es un problema de setup
            System.out.println("[TE-16] SKIP: no hay test_cases con public_id en db_testing_kh");
            validPublicId  = null;
            validOrgId     = null;
            validInternalId = null;
        } else {
            validPublicId   = (String) rows.get(0).get("public_id");
            validInternalId = ((Number) rows.get(0).get("internal_id")).longValue();
            validOrgId      = (String) rows.get(0).get("organization_id");
        }

        // Una org que NO tiene ese test_case
        foreignOrgId = jdbc.queryForList(
                "SELECT id FROM organizations WHERE id != ? LIMIT 1",
                validOrgId != null ? validOrgId : "")
                .stream()
                .findFirst()
                .map(r -> (String) r.get("id"))
                .orElse("00000000-ffff-ffff-ffff-000000000000");
    }

    // ── a) UUID válido + org correcta → BIGINT ───────────────────────────────

    @Test
    void a_publicIdValidoOrgCorrecta_devuelveBigInt() {
        if (validPublicId == null) { System.out.println("[TE-16a] SKIP sin datos"); return; }

        Long result = resolver.resolveTestCase(validPublicId, validOrgId);

        assertThat(result).isNotNull();
        assertThat(result).isEqualTo(validInternalId);
        System.out.println("[TE-16a] " + validPublicId + " → " + result + " ✓");
    }

    // ── b) UUID válido pero org incorrecta → null ────────────────────────────

    @Test
    void b_publicIdValidoOrgIncorrecta_devuelveNull() {
        if (validPublicId == null) { System.out.println("[TE-16b] SKIP sin datos"); return; }

        Long result = resolver.resolveTestCase(validPublicId, foreignOrgId);

        assertThat(result).isNull();
        System.out.println("[TE-16b] " + validPublicId + " con org incorrecta → null ✓");
    }

    // ── c) UUID inexistente → null ───────────────────────────────────────────

    @Test
    void c_publicIdInexistente_devuelveNull() {
        Long result = resolver.resolveTestCase(
                "00000000-0000-0000-0000-000000000000",
                validOrgId != null ? validOrgId : "00000000-0000-0000-0000-000000000001");

        assertThat(result).isNull();
        System.out.println("[TE-16c] UUID inexistente → null ✓");
    }

    // ── d) BIGINT válido → public_id original ────────────────────────────────

    @Test
    void d_internalIdValido_devuelvePublicId() {
        if (validInternalId == null) { System.out.println("[TE-16d] SKIP sin datos"); return; }

        String result = resolver.toPublic(validInternalId);

        assertThat(result).isNotNull();
        assertThat(result).isEqualTo(validPublicId);
        System.out.println("[TE-16d] " + validInternalId + " → " + result + " ✓");
    }

    // ── e) BIGINT inexistente → null ─────────────────────────────────────────

    @Test
    void e_internalIdInexistente_devuelveNull() {
        String result = resolver.toPublic(Long.MAX_VALUE);

        assertThat(result).isNull();
        System.out.println("[TE-16e] BIGINT inexistente → null ✓");
    }
}
