package com.kraken.security;

import java.util.Set;

/**
 * Contexto de acceso JWT para validación de organización y roles.
 * Sustituye a JwtClaims en OrgAccessValidator.
 */
public interface JwtAccessContext {
    String getOrganizationId();
    boolean hasRole(String roleName);
    boolean isCrossOrgAccess();
    String getUserId();
}
