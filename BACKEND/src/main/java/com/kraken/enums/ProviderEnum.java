package com.kraken.enums;

public enum ProviderEnum {
    JIRA,
    AZURE_DEVOPS;

    public static ProviderEnum from(String provider) {
        if (provider == null || provider.isBlank()) {
            throw new IllegalArgumentException("Provider is required");
        }

        String normalized = provider.trim().toLowerCase();
        return switch (normalized) {
            case "jira" -> JIRA;
            case "azure_devops" -> AZURE_DEVOPS;
            default -> throw new IllegalArgumentException("Unsupported provider: " + provider);
        };
    }
}