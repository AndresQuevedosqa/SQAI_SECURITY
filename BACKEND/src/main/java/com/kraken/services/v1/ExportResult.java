package com.kraken.services.v1;

public record ExportResult(
    String status,
    String externalId,
    String externalUrl,
    String errorDetail,
    Exception exception,
    String providerCaseReference
) {
}