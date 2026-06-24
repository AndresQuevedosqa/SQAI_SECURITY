package com.sqai.strategies.controller;

import com.sqai.strategies.dto.StrategyCommentRequest;
import com.sqai.strategies.dto.StrategyGenerationRequest;
import com.sqai.strategies.dto.StrategyJobResponse;
import com.sqai.strategies.dto.StrategyResponse;
import com.sqai.strategies.service.StrategyCommentService;
import com.sqai.strategies.service.StrategyService;
import com.sqai.strategies.repository.StrategyAuditRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.security.Principal;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/strategies")
@RequiredArgsConstructor
public class StrategyController {
    private final StrategyService strategyService;
    private final StrategyCommentService commentService;
    @Autowired
    private StrategyAuditRepository auditRepository;

    @DeleteMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> deleteStrategy(@PathVariable Long id, Principal principal) {
        strategyService.deleteStrategy(id, principal != null ? principal.getName() : "user", principal);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/audit")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> getAudit(@PathVariable Long id) {
        return ResponseEntity.ok(auditRepository.findByStrategyIdOrderByTimestampDesc(id));
    }

    @PostMapping(consumes = {"multipart/form-data"})
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<StrategyJobResponse> generateStrategy(
            @ModelAttribute StrategyGenerationRequest request,
            Principal principal) {
        StrategyJobResponse response = strategyService.createGenerationJob(request, principal);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @GetMapping("/jobs/{jobId}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> getGenerationJob(@PathVariable String jobId, Principal principal) {
        StrategyJobResponse response = strategyService.getGenerationJob(jobId, principal);
        return response != null ? ResponseEntity.ok(response) : ResponseEntity.notFound().build();
    }

    @GetMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> listStrategies(Principal principal) {
        return ResponseEntity.ok(strategyService.listStrategies(principal));
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> getStrategy(@PathVariable Long id, Principal principal) {
        var s = strategyService.getStrategy(id, principal);
        return s != null ? ResponseEntity.ok(s) : ResponseEntity.notFound().build();
    }

    @GetMapping("/{id}/versions")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> getVersions(@PathVariable Long id,
                                         @RequestParam(name = "include_archived", defaultValue = "false") boolean includeArchived,
                                         Principal principal) {
        var versions = strategyService.getVersions(id, includeArchived, principal);
        return versions != null ? ResponseEntity.ok(versions) : ResponseEntity.notFound().build();
    }

    @GetMapping("/{id}/versions/{version}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> getVersion(@PathVariable Long id, @PathVariable Integer version, Principal principal) {
        var s = strategyService.getVersion(id, version, principal);
        return s != null ? ResponseEntity.ok(s) : ResponseEntity.notFound().build();
    }

    @DeleteMapping("/{id}/versions/{version}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> deleteVersion(@PathVariable Long id, @PathVariable Integer version, Principal principal) {
        var result = strategyService.deleteVersion(id, version, principal != null ? principal.getName() : "user", principal);
        if (!result.deleted()) {
            return ResponseEntity.notFound().build();
        }
        if (result.strategyDeleted()) {
            return ResponseEntity.ok(Map.of("strategyDeleted", true));
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/export")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> exportStrategy(@PathVariable Long id,
                                            @RequestParam(name = "format", defaultValue = "md") String format,
                                            Principal principal) {
        var result = strategyService.exportStrategy(id, format, principal != null ? principal.getName() : "user", principal);
        if (result == null) {
            return ResponseEntity.notFound().build();
        }

        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(result.contentType()))
            .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + result.fileName() + "\"")
            .body(result.data());
    }

    @PutMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> editStrategy(@PathVariable Long id, @RequestBody StrategyGenerationRequest req, Principal principal) {
        var s = strategyService.editStrategy(id, req, principal);
        return s != null ? ResponseEntity.ok(s) : ResponseEntity.notFound().build();
    }

    @PostMapping("/{id}/comments")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> addComment(@PathVariable Long id,
                                        @Valid @RequestBody StrategyCommentRequest request,
                                        Principal principal) {
        var result = commentService.addComment(id, request, principal != null ? principal.getName() : "user");
        if (result == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @GetMapping("/{id}/comments")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<?> listComments(@PathVariable Long id) {
        return ResponseEntity.ok(commentService.listComments(id));
    }
}
