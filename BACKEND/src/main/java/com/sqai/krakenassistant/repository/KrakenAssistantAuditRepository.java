package com.sqai.krakenassistant.repository;

import com.sqai.krakenassistant.entity.KrakenAssistantAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface KrakenAssistantAuditRepository extends JpaRepository<KrakenAssistantAudit, String> {
}