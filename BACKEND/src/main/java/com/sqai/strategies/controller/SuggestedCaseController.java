package com.sqai.strategies.controller;

import com.sqai.strategies.entity.SuggestedCase;
import com.sqai.strategies.service.SuggestedCaseService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/suggested-case")
public class SuggestedCaseController {
    private final SuggestedCaseService service;

    public SuggestedCaseController(SuggestedCaseService service) {
        this.service = service;
    }

    @GetMapping
    public List<SuggestedCase> getAll() {
        return service.findAll();
    }

    @GetMapping("/{id}")
    public ResponseEntity<SuggestedCase> getById(@PathVariable Long id) {
        return service.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public SuggestedCase create(@RequestBody SuggestedCase item) {
        return service.save(item);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deleteById(id);
        return ResponseEntity.noContent().build();
    }
}
