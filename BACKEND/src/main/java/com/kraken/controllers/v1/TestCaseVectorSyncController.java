package com.kraken.controllers.v1;

import com.kraken.dto.responses.v1.TestCaseVectorSyncResultDTO;
import com.kraken.enums.Permission;
import com.kraken.annotations.RequirePermission;
import com.kraken.dto.responses.v1.TestCaseVectorSyncCountersDTO;
import com.kraken.services.v1.TestCaseVectorSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controlador REST para la sincronización de casos de prueba con vectores.
 * Expone endpoints que permiten:
 * </p>
 * <ul>
 *   <li>Sincronizar los casos de prueba aprobados.</li>
 *   <li>Actualizar la información de los casos de prueba aprobados.</li>
 *   <li>Eliminar los casos de prueba desaprobados.</li>
 *   <li>Eliminar los casos de prueba marcados como eliminados.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/test-cases/sync")
@RequiredArgsConstructor
public class TestCaseVectorSyncController {

    private final TestCaseVectorSyncService service;

    @PostMapping("/approved")
    @RequirePermission(Permission.TEST_CASE_VECTOR_SYNC_APROVE)
    public ResponseEntity<TestCaseVectorSyncResultDTO> approved() {
        return ResponseEntity.ok(service.syncApproved());
    }

    @PostMapping("/update-approved")
    @RequirePermission(Permission.TEST_CASE_VECTOR_SYNC_EDIT) 
    public ResponseEntity<TestCaseVectorSyncResultDTO> updateApproved() {
        return ResponseEntity.ok(service.updateApproved());
    }

    @PostMapping("/delete-disapproved")
    @RequirePermission(Permission.TEST_CASE_VECTOR_SYNC_DELETE_DISAPPROVED) 
    public ResponseEntity<TestCaseVectorSyncResultDTO> deleteDisapproved() {
        return ResponseEntity.ok(service.deleteDisapproved());
    }

    @PostMapping("/delete-deleted")
    @RequirePermission(Permission.TEST_CASE_VECTOR_SYNC_DELETE) 
    public ResponseEntity<TestCaseVectorSyncResultDTO> deleteDeleted() {
        return ResponseEntity.ok(service.deleteDeleted());
    }

    @org.springframework.web.bind.annotation.GetMapping("/counters")
    public ResponseEntity<TestCaseVectorSyncCountersDTO> counters() {
        return ResponseEntity.ok(service.counters());
    }
}
