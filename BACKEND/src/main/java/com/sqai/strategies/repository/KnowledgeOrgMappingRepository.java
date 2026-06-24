package com.sqai.strategies.repository;

import com.sqai.strategies.entity.KnowledgeOrgMapping;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface KnowledgeOrgMappingRepository extends JpaRepository<KnowledgeOrgMapping, Long> {
    Optional<KnowledgeOrgMapping> findByKrakenOrgUuid(String krakenOrgUuid);
}
