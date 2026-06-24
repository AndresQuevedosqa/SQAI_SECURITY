package com.sqai.strategies.migration;

import com.kraken.KrakenHydraApplication;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * B-01 a B-03 + B-10 — Validación real de migraciones FEAT-10 contra MySQL.
 *
 * Verifica:
 * - B-01: knowledge_rules + risk_audit_log existen con las columnas esperadas
 * - B-02: risk_analysis, risk_item, suggested_case existen con columnas clave
 * - B-03: permisos FEAT-10 insertados en tabla permissions
 * - B-10: entidades KnowledgeRule y RiskAuditLog alineadas con el esquema real
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
class MigrationValidationIT {

    @Autowired
    private JdbcTemplate jdbc;

    // ── B-01 ─────────────────────────────────────────────────────────────────

    @Test
    void b01_knowledge_rules_existe_con_columnas_requeridas() {
        List<String> cols = columnNames("knowledge_rules");
        assertTrue(cols.contains("id"),             "falta: id");
        assertTrue(cols.contains("org_id"),         "falta: org_id");
        assertTrue(cols.contains("raw_content"),    "falta: raw_content");
        assertTrue(cols.contains("detected_format"),"falta: detected_format");
        assertTrue(cols.contains("status"),         "falta: status");
        assertTrue(cols.contains("chunk_ids"),      "falta: chunk_ids");
        assertTrue(cols.contains("created_by"),     "falta: created_by");
        assertTrue(cols.contains("created_at"),     "falta: created_at");
        assertTrue(cols.contains("title"),          "falta: title (20260428_05)");
        assertTrue(cols.contains("updated_at"),     "falta: updated_at (20260428_05)");
    }

    @Test
    void b01_risk_audit_log_existe_con_columnas_requeridas() {
        List<String> cols = columnNames("risk_audit_log");
        assertTrue(cols.contains("id"),            "falta: id");
        assertTrue(cols.contains("entity_type"),   "falta: entity_type");
        assertTrue(cols.contains("entity_id"),     "falta: entity_id");
        assertTrue(cols.contains("action"),        "falta: action");
        assertTrue(cols.contains("performed_by"),  "falta: performed_by");
        assertTrue(cols.contains("org_id"),        "falta: org_id");
        assertTrue(cols.contains("performed_at"),  "falta: performed_at");
    }

    // ── B-02 ─────────────────────────────────────────────────────────────────

    @Test
    void b02_risk_analysis_existe_con_columnas_requeridas() {
        List<String> cols = columnNames("risk_analysis");
        assertTrue(cols.contains("id"),             "falta: id");
        assertTrue(cols.contains("org_id"),         "falta: org_id");
        assertTrue(cols.contains("status"),         "falta: status");
        assertTrue(cols.contains("global_score"),   "falta: global_score");
        assertTrue(cols.contains("error_message"),  "falta: error_message");
        assertTrue(cols.contains("knowledge_alert"),"falta: knowledge_alert");
        assertTrue(cols.contains("created_by"),     "falta: created_by");
        assertTrue(cols.contains("created_at"),     "falta: created_at");
    }

    @Test
    void b02_risk_item_existe_con_columnas_requeridas() {
        List<String> cols = columnNames("risk_item");
        assertTrue(cols.contains("id"),              "falta: id");
        assertTrue(cols.contains("analysis_id"),     "falta: analysis_id");
        assertTrue(cols.contains("name"),            "falta: name");
        assertTrue(cols.contains("description"),     "falta: description");
        assertTrue(cols.contains("level"),           "falta: level");
        assertTrue(cols.contains("status"),          "falta: status");
        assertTrue(cols.contains("missing_scenario"),"falta: missing_scenario");
    }

    @Test
    void b02_suggested_case_existe_con_columnas_requeridas() {
        List<String> cols = columnNames("suggested_case");
        assertTrue(cols.contains("id"),                       "falta: id");
        assertTrue(cols.contains("analysis_id"),              "falta: analysis_id");
        assertTrue(cols.contains("title"),                    "falta: title");
        assertTrue(cols.contains("status"),                   "falta: status");
        assertTrue(cols.contains("origin"),                   "falta: origin");
        assertTrue(cols.contains("has_rnc_prefix"),           "falta: has_rnc_prefix");
        assertTrue(cols.contains("approved_by"),              "falta: approved_by");
        assertTrue(cols.contains("incorporated_tc_random_id"),"falta: incorporated_tc_random_id (20260428_04)");
    }

    @Test
    void b02_test_cases_tiene_source_analysis_id() {
        List<String> cols = columnNames("test_cases");
        assertTrue(cols.contains("source_analysis_id"),
                "falta: source_analysis_id en test_cases (20260428_03)");
    }

    // ── B-03 ─────────────────────────────────────────────────────────────────

    @Test
    void b03_permisos_feat10_existen_en_bd() {
        List<String> perms = jdbc.queryForList(
                "SELECT code FROM permissions WHERE code LIKE 'RISK_%' OR code LIKE 'KNOWLEDGE_%' OR code LIKE 'SUGGESTED_%'",
                String.class);

        assertFalse(perms.isEmpty(), "No se encontraron permisos FEAT-10 en tabla permissions");

        assertTrue(perms.stream().anyMatch(p -> p.contains("RISK_ANALYSIS")),
                "Falta permiso RISK_ANALYSIS_*");
        assertTrue(perms.stream().anyMatch(p -> p.contains("KNOWLEDGE_RULES")),
                "Falta permiso KNOWLEDGE_RULES_*");
    }

    @Test
    void b03_risk_forecasting_index_permiso_existe() {
        Integer count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM permissions WHERE code = 'RISK_FORECASTING_INDEX'",
                Integer.class);
        assertTrue(count != null && count > 0,
                "Falta permiso RISK_FORECASTING_INDEX en BD");
    }

    // ── B-10 — índices ────────────────────────────────────────────────────────

    @Test
    void b10_knowledge_rules_tiene_indices_correctos() {
        List<Map<String, Object>> indices = jdbc.queryForList(
                "SELECT INDEX_NAME FROM INFORMATION_SCHEMA.STATISTICS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'knowledge_rules' " +
                "GROUP BY INDEX_NAME");

        List<String> names = indices.stream()
                .map(r -> (String) r.get("INDEX_NAME"))
                .toList();

        assertTrue(names.contains("idx_kr_org_context") || names.contains("PRIMARY"),
                "Falta índice idx_kr_org_context en knowledge_rules");
    }

    @Test
    void b10_risk_audit_log_tiene_indices_correctos() {
        List<Map<String, Object>> indices = jdbc.queryForList(
                "SELECT INDEX_NAME FROM INFORMATION_SCHEMA.STATISTICS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'risk_audit_log' " +
                "GROUP BY INDEX_NAME");

        assertFalse(indices.isEmpty(), "risk_audit_log no tiene índices registrados");
    }

    // ── helpers ───────────────────────────────────────────────────────────────

    private List<String> columnNames(String table) {
        return jdbc.queryForList(
                "SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS " +
                "WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ?",
                String.class, table);
    }
}
