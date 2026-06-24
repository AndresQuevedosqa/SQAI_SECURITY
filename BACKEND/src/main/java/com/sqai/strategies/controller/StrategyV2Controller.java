package com.sqai.strategies.controller;

import com.sqai.strategies.dto.StrategyV2Request;
import com.sqai.strategies.dto.StrategyV2Response;
import com.sqai.strategies.service.StrategyV2Service;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

@RestController
@RequestMapping("/api/v1/strategies/v2")
@RequiredArgsConstructor
public class StrategyV2Controller {
    private final StrategyV2Service strategyV2Service;

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<StrategyV2Response> createStrategyV2(
            @Valid @RequestBody StrategyV2Request request,
            Principal principal) {
        StrategyV2Response response = strategyV2Service.createStrategyV2(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<StrategyV2Response> getStrategyV2(@PathVariable Long id) {
        StrategyV2Response response = strategyV2Service.getStrategyV2(id);
        return response != null ? ResponseEntity.ok(response) : ResponseEntity.notFound().build();
    }
}
