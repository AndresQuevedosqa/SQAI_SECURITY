package com.sqai.strategies.controller;

import com.sqai.strategies.entity.RiskAuditLog;
import com.sqai.strategies.service.RiskAuditLogService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/risk-audit-log")
public class RiskAuditLogController {
    private final RiskAuditLogService service;

    public RiskAuditLogController(RiskAuditLogService service) {
        this.service = service;
    }

    @GetMapping
    public List<RiskAuditLog> getAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<RiskAuditLog> getById(@PathVariable Long id) {
        return service.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public RiskAuditLog create(@RequestBody RiskAuditLog log) {
        return service.save(log);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
