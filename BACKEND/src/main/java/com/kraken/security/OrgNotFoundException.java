package com.kraken.security;

public class OrgNotFoundException extends RuntimeException {
    public OrgNotFoundException(String orgId) {
        super("Organization not found or inactive: " + orgId);
    }
}
