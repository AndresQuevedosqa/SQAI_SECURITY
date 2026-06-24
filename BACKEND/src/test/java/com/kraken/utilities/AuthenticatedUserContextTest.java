package com.kraken.utilities;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AuthenticatedUserContextTest {
    @Test
    void isCrossOrgAccess_returnsTrueWhenTrue() {
        SecurityUtils.AuthenticatedUserContext ctx = new SecurityUtils.AuthenticatedUserContext("user@acme.com", 1, true);
        assertTrue(ctx.isCrossOrgAccess());
    }

    @Test
    void isCrossOrgAccess_returnsFalseWhenNull() {
        SecurityUtils.AuthenticatedUserContext ctx = new SecurityUtils.AuthenticatedUserContext("user@acme.com", 1, null);
        assertFalse(ctx.isCrossOrgAccess());
    }

    @Test
    void isCrossOrgAccess_returnsFalseWhenFalse() {
        SecurityUtils.AuthenticatedUserContext ctx = new SecurityUtils.AuthenticatedUserContext("user@acme.com", 1, false);
        assertFalse(ctx.isCrossOrgAccess());
    }
}
