package com.sqai.krakenassistant.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCache;
import org.springframework.cache.support.SimpleCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Configuración centralizada de todos los caches Caffeine del sistema.
 *
 * Define un CacheManager bean @Primary que reemplaza la auto-config de Spring Boot
 * (que solo soporta un spec global). Esto permite TTLs independientes por cache.
 *
 * Caches registrados:
 *  - destinationValidation   : TTL default (600s)
 *  - connectionActive        : TTL default (600s)
 *  - userSecurityContext     : TTL default (600s)
 *  - kraken-action-catalog   : TTL 30min — catálogo global Kraken (FEAT-14, D-T-E)
 */
@Configuration
public class KrakenCacheConfig {

    @Value("${cache.default.ttl-seconds:600}")
    private long defaultTtlSeconds;

    @Value("${cache.default.max-size:500}")
    private long defaultMaxSize;

    @Value("${cache.kraken-action-catalog.ttl-minutes:30}")
    private long krakenCatalogTtlMinutes;

    @Value("${cache.kraken-action-catalog.max-size:500}")
    private long krakenCatalogMaxSize;

    @Bean
    @Primary
    public CacheManager cacheManager() {
        SimpleCacheManager manager = new SimpleCacheManager();
        manager.setCaches(List.of(
            buildCache("destinationValidation",   defaultMaxSize, defaultTtlSeconds,      TimeUnit.SECONDS),
            buildCache("connectionActive",         defaultMaxSize, defaultTtlSeconds,      TimeUnit.SECONDS),
            buildCache("userSecurityContext",      defaultMaxSize, defaultTtlSeconds,      TimeUnit.SECONDS),
            buildCache("kraken-action-catalog",    krakenCatalogMaxSize, krakenCatalogTtlMinutes, TimeUnit.MINUTES)
        ));
        return manager;
    }

    private CaffeineCache buildCache(String name, long maxSize, long ttl, TimeUnit unit) {
        return new CaffeineCache(name,
            Caffeine.newBuilder()
                .maximumSize(maxSize)
                .expireAfterWrite(ttl, unit)
                .build());
    }
}