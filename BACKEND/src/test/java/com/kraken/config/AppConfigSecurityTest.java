package com.kraken.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertThrows;

class AppConfigSecurityTest {

    private final AppConfig appConfig = new AppConfig();

    @Test
    void sec05_exportHttpClient_rejectsHttpUrls() {
        var client = appConfig.exportHttpClient();

        assertThrows(IllegalArgumentException.class,
            () -> client.getForEntity("http://localhost:65535", String.class));
    }

    @Test
    void sec05_validationHttpClient_rejectsHttpUrls() {
        var client = appConfig.validationHttpClient();

        assertThrows(IllegalArgumentException.class,
            () -> client.getForEntity("http://localhost:65535", String.class));
    }
}