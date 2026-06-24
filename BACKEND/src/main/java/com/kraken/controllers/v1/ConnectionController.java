package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.CreateIntegrationConnectionRequestDTO;
import com.kraken.dto.requests.v1.UpdateConnectionStatusRequestDTO;
import com.kraken.dto.requests.v1.UpdateIntegrationConnectionRequestDTO;
import com.kraken.dto.responses.v1.ConnectionActiveResponseDTO;
import com.kraken.dto.responses.v1.ConnectionDestinationResponseDTO;
import com.kraken.dto.responses.v1.ConnectionTestResult;
import com.kraken.dto.responses.v1.IntegrationConnectionResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.ConnectionServiceInterface;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/integrations/connections")
@RequiredArgsConstructor
public class ConnectionController {

    private final ConnectionServiceInterface connectionService;

    @PostMapping
    @RequirePermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)
    public ResponseEntity<IntegrationConnectionResponseDTO> createConnection(
        @Valid @RequestBody CreateIntegrationConnectionRequestDTO request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(connectionService.createConnection(request));
    }

    @GetMapping
    @RequirePermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)
    public ResponseEntity<List<IntegrationConnectionResponseDTO>> listConnections(
        @RequestParam(required = false) String provider,
        @RequestParam(required = false) String environment,
        @RequestParam(required = false) String status
    ) {
        return ResponseEntity.ok(connectionService.listConnections(provider, environment, status));
    }

    @GetMapping("/active")
    @RequirePermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)
    public ResponseEntity<List<ConnectionActiveResponseDTO>> getActiveConnections() {
        return ResponseEntity.ok(connectionService.getActiveConnections());
    }

    @GetMapping("/{id}/destinations")
    @RequirePermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)
    public ResponseEntity<List<ConnectionDestinationResponseDTO>> getConnectionDestinations(
            @PathVariable String id,
            @RequestParam(name = "state", required = false) String stateFilter) {
        return ResponseEntity.ok(connectionService.getConnectionDestinations(id, stateFilter));
    }

    @PutMapping("/{id}")
    @RequirePermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)
    public ResponseEntity<IntegrationConnectionResponseDTO> updateConnection(
        @PathVariable String id,
        @Valid @RequestBody UpdateIntegrationConnectionRequestDTO request
    ) {
        return ResponseEntity.ok(connectionService.updateConnection(id, request));
    }

    @PostMapping("/{id}/test")
    @RequirePermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)
    public ResponseEntity<ConnectionTestResult> testConnection(@PathVariable String id) {
        return ResponseEntity.ok(connectionService.testConnection(id));
    }

    @PatchMapping("/{id}/status")
    @RequirePermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)
    public ResponseEntity<IntegrationConnectionResponseDTO> updateStatus(
        @PathVariable String id,
        @Valid @RequestBody UpdateConnectionStatusRequestDTO request
    ) {
        return ResponseEntity.ok(connectionService.updateStatus(id, request.getStatus()));
    }
}
