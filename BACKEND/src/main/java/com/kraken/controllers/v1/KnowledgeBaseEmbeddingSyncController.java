package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.KnowledgeBaseApproveSyncRequestDTO;
import com.kraken.dto.requests.v1.KnowledgeBaseEmbeddingSyncRequestDTO;
import com.kraken.dto.requests.v1.KnowledgeBaseSingleIdRequestDTO;
import com.kraken.dto.responses.v1.TestCaseVectorSyncResultDTO;
import com.kraken.enums.Permission;
import com.kraken.services.v1.KnowledgeBaseEmbeddingSyncService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Controlador REST para la sincronización de registros de la base de conocimiento
 * con el servicio de embeddings (N8N workflow).
 *
 * Endpoint webhook destino:
 * POST https://workflows-dev.sqasa.co/webhook/api/v1/embeddings/sync
 */
@RestController
@RequestMapping("/api/v1/knowledge-base/sync")
@RequiredArgsConstructor
public class KnowledgeBaseEmbeddingSyncController {

    private final KnowledgeBaseEmbeddingSyncService service;

    /**
     * Sincronización de casos aprobados pendientes de sincronización.
     * POST /api/v1/knowledge-base/sync/approved
     */
    @PostMapping("/approved")
    @RequirePermission(Permission.KNOWLEDGE_BASE_SYNC)
    public ResponseEntity<TestCaseVectorSyncResultDTO> approved() {
        return ResponseEntity.ok(service.syncApproved());
    }

    /**
     * Sincronización de casos aprobados y actualizados pendientes de sincronización.
     * POST /api/v1/knowledge-base/sync/update-approved
     */
    @PostMapping("/update-approved")
    @RequirePermission(Permission.KNOWLEDGE_BASE_SYNC_UPDATE)
    public ResponseEntity<TestCaseVectorSyncResultDTO> updateApproved() {
        return ResponseEntity.ok(service.updateApproved());
    }

    /**
     * Marca un caso desaprobado específico por ID con deleted_at (soft delete).
     * La eliminación real en embeddings la realiza el endpoint /delete-deleted.
     * POST /api/v1/knowledge-base/sync/delete-disapproved
     * Body: { "id": 4192 }
     */
    @PostMapping("/delete-disapproved")
    @RequirePermission(Permission.KNOWLEDGE_BASE_SYNC_DELETE)
    public ResponseEntity<TestCaseVectorSyncResultDTO> deleteDisapproved(
            @Valid @RequestBody KnowledgeBaseSingleIdRequestDTO request
    ) {
        return ResponseEntity.ok(service.deleteDisapprovedById(request.id()));
    }

    /**
     * Sincronización de casos eliminados pendientes de eliminación.
     * POST /api/v1/knowledge-base/sync/delete-deleted
     */
    @PostMapping("/delete-deleted")
    @RequirePermission(Permission.KNOWLEDGE_BASE_SYNC)
    public ResponseEntity<TestCaseVectorSyncResultDTO> deleteDeleted() {
        return ResponseEntity.ok(service.deleteDeleted());
    }

    /**
     * Sincroniza los registros seleccionados por ID.
     * Recibe una lista de IDs desde el frontend (botón "Sincronizar seleccionados").
     * POST /api/v1/knowledge-base/sync/selected
     * Body: { "ids": [1, 2, 3] }
     */
    @PostMapping("/selected")
    @RequirePermission(Permission.KNOWLEDGE_BASE_SYNC)
    public ResponseEntity<TestCaseVectorSyncResultDTO> syncSelected(
            @Valid @RequestBody KnowledgeBaseEmbeddingSyncRequestDTO request
    ) {
        return ResponseEntity.ok(service.syncSelected(request.ids()));
    }

    /**
     * Sincroniza todos los registros que aún no han sido sincronizados (is_synced = false).
     * POST /api/v1/knowledge-base/sync/pending
     */
    @PostMapping("/pending")
    @RequirePermission(Permission.KNOWLEDGE_BASE_SYNC)
    public ResponseEntity<TestCaseVectorSyncResultDTO> syncPending() {
        return ResponseEntity.ok(service.syncPending());
    }

    /**
     * Aprueba casos y los deja listos para sincronización, enviándolos inmediatamente al webhook.
     * POST /api/v1/knowledge-base/sync/approved-pending
     * Body: { "ids": [1,2,3], "approvedBy": "user-id" }
     */
    @PostMapping("/approved-pending")
    @RequirePermission(Permission.KNOWLEDGE_BASE_SYNC)
    public ResponseEntity<TestCaseVectorSyncResultDTO> approveAndSyncPending(
            @Valid @RequestBody KnowledgeBaseApproveSyncRequestDTO request
    ) {
        return ResponseEntity.ok(service.approveAndSyncPending(request.ids(), request.approvedBy()));
    }

    /**
     * Elimina en embeddings los casos desaprobados.
     * POST /api/v1/knowledge-base/sync/remove-disapproved
     * Body: { "ids": [1,2,3] }
     */
    @PostMapping("/remove-disapproved")
    @RequirePermission(Permission.KNOWLEDGE_BASE_SYNC)
    public ResponseEntity<TestCaseVectorSyncResultDTO> removeDisapproved(
            @Valid @RequestBody KnowledgeBaseEmbeddingSyncRequestDTO request
    ) {
        return ResponseEntity.ok(service.removeDisapprovedFromEmbeddings(request.ids()));
    }

    /**
     * Realiza soft delete en knowledge_base_records y notifica IDs al webhook para limpieza de embeddings.
     * POST /api/v1/knowledge-base/sync/soft-delete
     * Body: { "ids": [1,2,3] }
     */
    @PostMapping("/soft-delete")
    @RequirePermission(Permission.KNOWLEDGE_BASE_SYNC)
    public ResponseEntity<TestCaseVectorSyncResultDTO> softDelete(
            @Valid @RequestBody KnowledgeBaseEmbeddingSyncRequestDTO request
    ) {
        return ResponseEntity.ok(service.softDeleteAndNotify(request.ids()));
    }

    /**
     * Retorna contadores: cuántos registros están sincronizados vs. pendientes.
     * GET /api/v1/knowledge-base/sync/counters
     */
    @GetMapping("/counters")
    @RequirePermission(Permission.KNOWLEDGE_BASE_INDEX)
    public ResponseEntity<Map<String, Long>> counters() {
        return ResponseEntity.ok(service.counters());
    }
}
