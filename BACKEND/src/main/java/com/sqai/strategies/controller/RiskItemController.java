package com.sqai.strategies.controller;

import com.sqai.strategies.entity.RiskItem;
import com.sqai.strategies.service.RiskItemService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/risk-item")
public class RiskItemController {
    private final RiskItemService service;

    public RiskItemController(RiskItemService service) {
        this.service = service;
    }

    @GetMapping
    public List<RiskItem> getAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<RiskItem> getById(@PathVariable Long id) {
        return service.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public RiskItem create(@RequestBody RiskItem item) {
        return service.save(item);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
