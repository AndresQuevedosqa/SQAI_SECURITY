package com.sqai.krakenassistant.service;

import com.sqai.krakenassistant.resolver.UuidIdResolver;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Valida existencia y pertenencia a org de un test_case dado su UUID público.
 * NO valida is_locked — D-T-B revertida en v1.1 (la validación LOCKED
 * ocurre en consolidación, out-of-scope FEAT-14).
 */
@Component
public class CaseValidator {

    private final UuidIdResolver uuidIdResolver;

    public CaseValidator(UuidIdResolver uuidIdResolver) {
        this.uuidIdResolver = uuidIdResolver;
    }

    /**
     * Resuelve el UUID público al BIGINT interno verificando org.
     * Si testCasePublicId es null, retorna null (campo opcional en la request).
     *
     * @throws KrakenAiException 404 si el caso no existe o no pertenece a la org.
     */
    public Long resolveAndValidate(String testCasePublicId, String orgId) {
        if (testCasePublicId == null) return null;

        Long internalId = uuidIdResolver.resolveTestCase(testCasePublicId, orgId);
        if (internalId == null) {
            throw new KrakenAiException(
                    "KRAKEN_AI_010_TEST_CASE_NOT_FOUND",
                    HttpStatus.NOT_FOUND,
                    "Test case not found or does not belong to your organization."
            );
        }
        return internalId;
    }
}