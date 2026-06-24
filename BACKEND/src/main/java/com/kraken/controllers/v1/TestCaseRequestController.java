package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.dto.requests.v1.AcceptRejectToggleRequestDTO;
import com.kraken.dto.requests.v1.TestCaseModifyRequestDTO;
import com.kraken.dto.responses.v1.TestCaseRequestCountersResponseDTO;
import com.kraken.dto.responses.v1.TestCaseRequestModifyResponseDTO;
import com.kraken.enums.Permission;
import com.kraken.dto.responses.v1.MessageResponseDTO;
import com.kraken.services.v1.TestCaseRequestFlowService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import com.kraken.exceptions.BusinessException;
import com.kraken.dto.responses.v1.TestCaseRequestResponseDTO;
import com.kraken.services.v1.TestCaseRequestService;
import java.util.Map;


/**
 * Controlador REST para la gestión del flujo de solicitudes de casos de prueba.
 * Expone endpoints que permiten:
 * <ul>
 *   <li>Marcar una solicitud de caso de prueba como aceptada o revertir su estado.</li>
 *   <li>Marcar una solicitud de caso de prueba como rechazada o revertir su estado.</li>
 *   <li>Modificar los detalles de una solicitud de caso de prueba (título, descripción, sector de negocio).</li>
 *   <li>Registrar la fecha de finalización de la revisión de una solicitud, si aún no existe.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/v1/test-case-requests")
@RequiredArgsConstructor
public class TestCaseRequestController {

    private final TestCaseRequestFlowService service;
    private final TestCaseRequestService testCaseRequestService;
    private final com.kraken.repositories.UserRepository userRepository;
    private final com.kraken.repositories.TestCaseRequestRepository testCaseRequestRepository;

    @PostMapping("/{requestId}/accept")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_ACCEPT)
    public ResponseEntity<TestCaseRequestCountersResponseDTO> toggleAccept(@PathVariable String requestId,
                                                                           @Valid @RequestBody AcceptRejectToggleRequestDTO body) {
        // Validación manual de organización cruzada
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        String userEmail = auth.getName();
        com.kraken.models.User user = userRepository.findByEmail(userEmail).orElseThrow();
        com.kraken.models.Organization userOrg = user.getDefaultOrganization();
        com.kraken.models.TestCaseRequest testCaseRequest = testCaseRequestRepository.findByRequestId(requestId).orElse(null);
        if (testCaseRequest == null || testCaseRequest.getUser() == null || testCaseRequest.getUser().getDefaultOrganization() == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND).build();
        }
        com.kraken.models.Organization requestOrg = testCaseRequest.getUser().getDefaultOrganization();
        if (!userOrg.getId().equals(requestOrg.getId())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(service.toggleAccept(requestId, body.currentStatus(), body.index()));
    }

    @PostMapping("/{requestId}/reject")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_DELETE)
    public ResponseEntity<TestCaseRequestCountersResponseDTO> toggleReject(@PathVariable String requestId,
                                                                           @Valid @RequestBody AcceptRejectToggleRequestDTO body) {
        // Validación manual de organización cruzada
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        String userEmail = auth.getName();
        com.kraken.models.User user = userRepository.findByEmail(userEmail).orElseThrow();
        com.kraken.models.Organization userOrg = user.getDefaultOrganization();
        com.kraken.models.TestCaseRequest testCaseRequest = testCaseRequestRepository.findByRequestId(requestId).orElse(null);
        if (testCaseRequest == null || testCaseRequest.getUser() == null || testCaseRequest.getUser().getDefaultOrganization() == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND).build();
        }
        com.kraken.models.Organization requestOrg = testCaseRequest.getUser().getDefaultOrganization();
        if (!userOrg.getId().equals(requestOrg.getId())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(service.toggleReject(requestId, body.currentStatus(), body.index()));
    }

    @PostMapping("/{requestId}/modify")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_EDIT)
    public ResponseEntity<TestCaseRequestModifyResponseDTO> modify(@PathVariable String requestId,
                                                                   @Valid @RequestBody TestCaseModifyRequestDTO body) {
        if (!requestId.equals(body.requestId())) {
            return ResponseEntity.badRequest().build();
        }
        // Validación manual de organización cruzada
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        String userEmail = auth.getName();
        com.kraken.models.User user = userRepository.findByEmail(userEmail).orElseThrow();
        com.kraken.models.Organization userOrg = user.getDefaultOrganization();
        com.kraken.models.TestCaseRequest testCaseRequest = testCaseRequestRepository.findByRequestId(requestId).orElse(null);
        if (testCaseRequest == null || testCaseRequest.getUser() == null || testCaseRequest.getUser().getDefaultOrganization() == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND).build();
        }
        com.kraken.models.Organization requestOrg = testCaseRequest.getUser().getDefaultOrganization();
        if (!userOrg.getId().equals(requestOrg.getId())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }
        return ResponseEntity.ok(service.modify(body.requestId(), body.index(), body.title(), body.description(), body.detail(), body.businessSector()));
    }

    @PostMapping("/{requestId}/review-end")
    @RequirePermission(Permission.TEST_CASE_GENERATOR_FINALIZE)
    public ResponseEntity<MessageResponseDTO> markReviewEnd(@PathVariable String requestId) {
        // Validación manual de organización cruzada
        org.springframework.security.core.Authentication auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
        String userEmail = auth.getName();
        com.kraken.models.User user = userRepository.findByEmail(userEmail).orElseThrow();
        com.kraken.models.Organization userOrg = user.getDefaultOrganization();
        com.kraken.models.TestCaseRequest testCaseRequest = testCaseRequestRepository.findByRequestId(requestId).orElse(null);
        if (testCaseRequest == null || testCaseRequest.getUser() == null || testCaseRequest.getUser().getDefaultOrganization() == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.NOT_FOUND).build();
        }
        com.kraken.models.Organization requestOrg = testCaseRequest.getUser().getDefaultOrganization();
        if (!userOrg.getId().equals(requestOrg.getId())) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.FORBIDDEN).build();
        }
        boolean updated = service.setReviewEndDateIfAbsent(requestId);
        if (!updated) {
            return ResponseEntity.status(HttpStatus.ACCEPTED)
                    .body(new MessageResponseDTO("registro ya existe"));
        }
        return ResponseEntity.ok(new MessageResponseDTO("marca de tiempo registrada"));
    }

    @PostMapping("/{id}/finalize-review")
    public ResponseEntity<?> finalizeReview(@PathVariable String id){
        try{
            TestCaseRequestResponseDTO response = testCaseRequestService.finalizeReviewByTestAutomationId(id);
            return ResponseEntity.ok(response);
        } catch (BusinessException e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of(
                    "error", e.getMessage(),
                    "retry", true
            ));
        }
    }

}
