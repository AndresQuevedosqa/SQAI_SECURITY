package com.kraken.security;

public class OrgAccessDeniedException extends RuntimeException {
    public OrgAccessDeniedException(String orgId) {
        super("Access denied to organization: " + orgId);
    }
}
