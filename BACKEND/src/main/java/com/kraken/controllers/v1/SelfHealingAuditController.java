package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.responses.v1.SelfHealingAuditItemResponseDTO;
import com.kraken.dto.responses.v1.SelfHealingMetricsResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.models.User;
import com.kraken.services.v1.SelfHealingAuditLogService;
import com.kraken.services.v1.SelfHealingMetricsService;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/self-healing")
@RequiredArgsConstructor
public class SelfHealingAuditController {

    private final SelfHealingAuditLogService selfHealingAuditLogService;
    private final SelfHealingMetricsService selfHealingMetricsService;
    private final SecurityUtils securityUtils;

    @GetMapping("/audit")
    @RequirePermission(Permission.LOGS_INDEX)
    public ResponseEntity<Page<SelfHealingAuditItemResponseDTO>> getSelfHealingAudit(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "30") int size,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String script,
            @RequestParam(required = false) String status) {

        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String organizationId = currentUser.getProfile().getApplication().getOrganizationId();

        Page<SelfHealingAuditItemResponseDTO> result = selfHealingAuditLogService.findAuditByOrganization(
                organizationId,
                page,
                size,
                fromDate,
                toDate,
                userId,
                script,
                status);

        return ResponseEntity.ok(result);
    }

    @GetMapping("/metrics")
    @RequirePermission(Permission.REPORTS_INDEX)
    public ResponseEntity<SelfHealingMetricsResponseDTO> getSelfHealingMetrics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate) {

        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String organizationId = currentUser.getProfile().getApplication().getOrganizationId();

        SelfHealingMetricsResponseDTO result = selfHealingMetricsService.getMetrics(
                organizationId,
                fromDate,
                toDate);

        return ResponseEntity.ok(result);
    }
}