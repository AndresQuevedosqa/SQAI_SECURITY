package com.sqai.krakenassistant.repository;

import com.sqai.krakenassistant.entity.KrakenActionCatalog;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface KrakenActionCatalogRepository extends JpaRepository<KrakenActionCatalog, String> {

    @Cacheable(value = "kraken-action-catalog", key = "'active'")
    List<KrakenActionCatalog> findAllByActiveTrue();

    @CacheEvict(value = "kraken-action-catalog", allEntries = true)
    default void evictAll() {}
}