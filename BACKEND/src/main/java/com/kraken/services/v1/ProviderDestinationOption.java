package com.kraken.services.v1;

public record ProviderDestinationOption(
    String id,
    String name,
    String path,
    String type,
    String state,
    String displayName,
    boolean selectable
) {
}
