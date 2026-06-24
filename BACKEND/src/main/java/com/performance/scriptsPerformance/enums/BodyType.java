package com.performance.scriptsPerformance.enums;

/**
 * Enumeración de tipos de body soportados en un request HTTP.
 * Define los diferentes formatos de serialización del cuerpo de la solicitud.
 */
public enum BodyType {
    NONE("None"),                    // Sin body
    JSON("JSON"),                    // application/json
    XML("XML"),                      // application/xml
    FORM_DATA("Form Data"),          // multipart/form-data
    URLENCODED("x-www-form-urlencoded"),  // application/x-www-form-urlencoded
    RAW("Raw"),                      // text/plain o raw bytes
    GRAPHQL("GraphQL"),              // application/graphql
    TEXT("Text");                    // text/plain

    private final String displayName;

    BodyType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getContentType() {
        return switch (this) {
            case NONE -> null;
            case JSON -> "application/json";
            case XML -> "application/xml";
            case FORM_DATA -> "multipart/form-data";
            case URLENCODED -> "application/x-www-form-urlencoded";
            case GRAPHQL -> "application/graphql";
            case RAW, TEXT -> "text/plain";
        };
    }

    public static BodyType fromString(String value) {
        if (value == null || value.isBlank()) {
            return NONE;
        }

        String normalized = value.trim().replace('-', '_').replace(' ', '_').toUpperCase();
        return switch (normalized) {
            case "NONE", "NULL" -> NONE;
            case "JSON" -> JSON;
            case "XML" -> XML;
            case "FORM", "FORM_DATA", "MULTIPART", "MULTIPART_FORM_DATA" -> FORM_DATA;
            case "URLENCODED", "URL_ENCODED", "X_WWW_FORM_URLENCODED", "APPLICATION_X_WWW_FORM_URLENCODED" -> URLENCODED;
            case "RAW" -> RAW;
            case "GRAPHQL" -> GRAPHQL;
            case "TEXT" -> TEXT;
            default -> NONE;
        };
    }
}
