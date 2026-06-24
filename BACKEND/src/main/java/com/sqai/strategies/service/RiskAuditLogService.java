package com.sqai.strategies.service;

import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.repository.RiskAuditLogRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;
import java.util.Optional;

@Service
public class RiskAuditLogService {
    private final RiskAuditLogRepository repository;

    public RiskAuditLogService(RiskAuditLogRepository repository) {
        this.repository = repository;
    }

    public List<RiskAuditLog> findAll() {
        return repository.findAll();
    }

    public Optional<RiskAuditLog> findById(Long id) {
        return repository.findById(id);
    }

    @Transactional
    public RiskAuditLog save(RiskAuditLog log) {
        return repository.save(log);
    }

    @Transactional
    public void deleteById(Long id) {
        repository.deleteById(id);
    }
}
