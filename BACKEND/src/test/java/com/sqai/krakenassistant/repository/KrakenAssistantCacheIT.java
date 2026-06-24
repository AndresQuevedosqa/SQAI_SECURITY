package com.sqai.krakenassistant.repository;

import com.kraken.KrakenHydraApplication;
import com.sqai.krakenassistant.entity.KrakenActionCatalog;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * TE-08 — Cache Caffeine del catálogo de acciones Kraken.
 *
 * Verifica:
 *   a) Tras evictAll(), la entrada "active" no existe en caché
 *   b) Tras findAllByActiveTrue(), la entrada "active" está en caché
 *   c) Segunda llamada retorna la misma instancia de List (cache hit, no DB round-trip)
 *   d) Tras evictAll(), la entrada desaparece de caché
 *
 * Usa Caffeine real (kraken-action-catalog, TTL=30min) — ningún bean mockeado.
 */
@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
class KrakenAssistantCacheIT {

    private static final String CACHE_NAME = "kraken-action-catalog";
    private static final String CACHE_KEY  = "active";

    @Autowired KrakenActionCatalogRepository catalogRepo;
    @Autowired CacheManager cacheManager;

    @BeforeEach
    void evictBeforeEach() {
        catalogRepo.evictAll();
    }

    // ── a) Caché vacío tras evict ─────────────────────────────────────────────

    @Test
    void te08a_cache_vacio_tras_evict() {
        Cache cache = cacheManager.getCache(CACHE_NAME);
        assertThat(cache).isNotNull();
        assertThat(cache.get(CACHE_KEY)).isNull();

        System.out.println("[TE-08a] Cache vacío tras evictAll ✓");
    }

    // ── b/c) Primera llamada puebla caché; segunda es hit ────────────────────

    @Test
    void te08b_primera_llamada_puebla_cache() {
        Cache cache = cacheManager.getCache(CACHE_NAME);
        assertThat(cache).isNotNull();

        // Primera llamada: cache miss → DB
        List<KrakenActionCatalog> primera = catalogRepo.findAllByActiveTrue();
        assertThat(cache.get(CACHE_KEY)).isNotNull();

        System.out.println("[TE-08b] Primera llamada pobló la caché, " + primera.size() + " acciones ✓");
    }

    @Test
    void te08c_segunda_llamada_es_cache_hit() {
        // Primera llamada carga la caché
        List<KrakenActionCatalog> primera = catalogRepo.findAllByActiveTrue();

        // Segunda llamada debe devolver la misma instancia (Caffeine retorna el objeto cacheado)
        List<KrakenActionCatalog> segunda = catalogRepo.findAllByActiveTrue();

        assertThat(segunda).isSameAs(primera);

        System.out.println("[TE-08c] Segunda llamada devuelve instancia cacheada (hit) ✓");
    }

    // ── d) Evict limpia la entrada ────────────────────────────────────────────

    @Test
    void te08d_evict_limpia_cache() {
        // Carga la caché
        catalogRepo.findAllByActiveTrue();
        Cache cache = cacheManager.getCache(CACHE_NAME);
        assertThat(cache).isNotNull();
        assertThat(cache.get(CACHE_KEY)).isNotNull();

        // Evict
        catalogRepo.evictAll();
        assertThat(cache.get(CACHE_KEY)).isNull();

        System.out.println("[TE-08d] evictAll limpia la entrada del caché ✓");
    }
}
