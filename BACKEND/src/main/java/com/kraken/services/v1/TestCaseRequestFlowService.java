package com.kraken.services.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kraken.dto.responses.v1.TestCaseRequestCountersResponseDTO;
import com.kraken.dto.responses.v1.TestCaseRequestModifyResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.TestCaseRequest;
import com.kraken.repositories.TestCaseRequestRepository;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
/**
 * Servicio para la gestión del flujo de solicitudes de casos de prueba
 * Se encarga de manejar las operaciones de aceptación, rechazo, modificación y cierre de revisión de solicitudes de casos de prueba, actualizando tanto los contadores como la estructura JSON
 * que representa los casos dentro de la solicitud.
 */

@Service
@RequiredArgsConstructor
public class TestCaseRequestFlowService {

    private final TestCaseRequestRepository repository;
    private final SecurityUtils securityUtils;
    private final ObjectMapper objectMapper;

    private TestCaseRequest findRequestInCurrentApplication(String requestId) {
        String currentApplicationId = securityUtils.getCurrentAuthenticatedUser()
                .getProfile()
                .getApplication()
                .getId();

        return repository.findByRequestIdAndLibraryApplicationId(requestId, currentApplicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Request no encontrado"));
    }

    /**
     * Localiza el {@link ObjectNode} del caso de prueba en la posición {@code index}
     * dentro del output persistido. Soporta ambos shapes del output:
     * <ul>
     *   <li>desenvuelto (modo síncrono): {@code {test_cases_output:{test_cases:...}}}</li>
     *   <li>anidado bajo {@code output} (async F8): {@code [{output:{test_cases_output:...}}]}</li>
     * </ul>
     * y tanto estructura agrupada (objeto por grupos basic/alternative/...) como
     * array plano. NO muta nada y NO crea nodos (a diferencia de {@code withArray});
     * el caller persiste {@code root} para conservar el shape original.
     *
     * @return el caso encontrado, o {@code null} si el índice o la estructura no aplican.
     */
    private ObjectNode locateTestCase(JsonNode root, int index) {
        ObjectNode base;
        if (root.isObject()) {
            base = (ObjectNode) root;
        } else if (root.isArray() && root.size() > 0 && root.get(0).isObject()) {
            base = (ObjectNode) root.get(0);
        } else {
            return null;
        }

        // Desenvolver `output` si viene anidado (shape async F8)
        if (base.has("output") && base.get("output").isObject()) {
            base = (ObjectNode) base.get("output");
        }

        JsonNode testCasesNode;
        if (base.has("test_cases_output") && base.get("test_cases_output").isObject()) {
            testCasesNode = base.get("test_cases_output").get("test_cases");
        } else if (base.has("test_cases")) {
            testCasesNode = base.get("test_cases");
        } else {
            return null;
        }
        if (testCasesNode == null) {
            return null;
        }

        if (testCasesNode.isObject()) {
            // Estructura agrupada: aplanar en el MISMO orden que el frontend
            // (flattenGroupedCases: basic, alternative, exceptional) para que el
            // `index` recibido apunte al mismo caso. Cualquier grupo extra no
            // estándar se recorre al final para no perder casos.
            java.util.List<String> groupOrder = new java.util.ArrayList<>(
                    java.util.Arrays.asList("basic", "alternative", "exceptional"));
            for (String fieldName : com.google.common.collect.Lists.newArrayList(testCasesNode.fieldNames())) {
                if (!groupOrder.contains(fieldName)) {
                    groupOrder.add(fieldName);
                }
            }
            int currentIdx = 0;
            for (String group : groupOrder) {
                JsonNode arr = testCasesNode.get(group);
                if (arr != null && arr.isArray()) {
                    for (JsonNode tc : arr) {
                        if (currentIdx == index) {
                            return tc.isObject() ? (ObjectNode) tc : null;
                        }
                        currentIdx++;
                    }
                }
            }
            return null;
        }

        if (testCasesNode.isArray()) {
            if (index < 0 || index >= testCasesNode.size()) {
                return null;
            }
            JsonNode tc = testCasesNode.get(index);
            return tc.isObject() ? (ObjectNode) tc : null;
        }

        return null;
    }

    @Transactional
    public TestCaseRequestCountersResponseDTO toggleAccept(String requestId, String currentStatus, int index) {
        TestCaseRequest entity = findRequestInCurrentApplication(requestId);

        String newStatus;
        if ("rejected".equalsIgnoreCase(currentStatus)) {
            entity.setDiscardedTestCases(Math.max(0, entity.getDiscardedTestCases() - 1));
        }
        if (!"accepted".equalsIgnoreCase(currentStatus)) {
            entity.setAcceptedTestCases(entity.getAcceptedTestCases() + 1);
            newStatus = "accepted";
        } else {
            entity.setAcceptedTestCases(Math.max(0, entity.getAcceptedTestCases() - 1));
            newStatus = "created";
        }

        // Persist status inside output JSON
        try {
            JsonNode root = objectMapper.readTree(entity.getOutput());
            ObjectNode tc = locateTestCase(root, index);
            if (tc != null) {
                tc.put("status", newStatus);
                entity.setOutput(root.toString());
            }
        } catch (Exception e) {
            // Keep counters even if JSON update fails
        }

        repository.save(entity);
        return new TestCaseRequestCountersResponseDTO(
                entity.getTestCasesCount(),
                entity.getAcceptedTestCases(),
                entity.getModifiedTestCases(),
                entity.getDiscardedTestCases(),
                newStatus
        );
    }

    @Transactional
    public TestCaseRequestCountersResponseDTO toggleReject(String requestId, String currentStatus, int index) {
        TestCaseRequest entity = findRequestInCurrentApplication(requestId);

        String newStatus;
        if ("accepted".equalsIgnoreCase(currentStatus)) {
            entity.setAcceptedTestCases(Math.max(0, entity.getAcceptedTestCases() - 1));
        }
        if (!"rejected".equalsIgnoreCase(currentStatus)) {
            entity.setDiscardedTestCases(entity.getDiscardedTestCases() + 1);
            newStatus = "rejected";
        } else {
            entity.setDiscardedTestCases(Math.max(0, entity.getDiscardedTestCases() - 1));
            newStatus = "created";
        }
        // Persist status inside output JSON
        try {
            JsonNode root = objectMapper.readTree(entity.getOutput());
            ObjectNode tc = locateTestCase(root, index);
            if (tc != null) {
                tc.put("status", newStatus);
                entity.setOutput(root.toString());
            }
        } catch (Exception e) {
            // Keep counters even if JSON update fails
        }

        repository.save(entity);
        return new TestCaseRequestCountersResponseDTO(
                entity.getTestCasesCount(),
                entity.getAcceptedTestCases(),
                entity.getModifiedTestCases(),
                entity.getDiscardedTestCases(),
                newStatus
        );
    }

    @Transactional
     public TestCaseRequestModifyResponseDTO modify(String requestId, int index, String title, String description, String detail, String businessSector) {
        TestCaseRequest entity = findRequestInCurrentApplication(requestId);

        try {
            JsonNode root = objectMapper.readTree(entity.getOutput());
            ObjectNode foundTestCase = locateTestCase(root, index);
            if (foundTestCase == null) throw new IllegalArgumentException("Index out of bounds for test_cases");

            String previousStatus = foundTestCase.hasNonNull("status") ? foundTestCase.get("status").asText() : "created";

            foundTestCase.put("title", title);
            foundTestCase.put("description", description);
            if (detail != null) foundTestCase.put("detail", detail);
            if (businessSector != null) foundTestCase.put("business_sector", businessSector);
            foundTestCase.put("status", "modified");

            if (!"modified".equalsIgnoreCase(previousStatus)) {
                entity.setModifiedTestCases(entity.getModifiedTestCases() + 1);
            }

            // persist the whole root (keeps original shape: root object or array)
            entity.setOutput(root.toString());
            repository.save(entity);

            return new TestCaseRequestModifyResponseDTO(
                    entity.getTestCasesCount(),
                    entity.getAcceptedTestCases(),
                    entity.getModifiedTestCases(),
                    entity.getDiscardedTestCases(),
                    "modified",
                    foundTestCase.toString()
            );
        } catch (Exception e) {
            throw new RuntimeException("Failed to modify test case in request output", e);
        }
    }

    @Transactional
    public boolean setReviewEndDateIfAbsent(String requestId) {
        TestCaseRequest entity = findRequestInCurrentApplication(requestId);

        if (entity.getReviewEndDate() != null) {
            return false;
        }

        entity.setReviewEndDate(LocalDateTime.now());
        repository.save(entity);
        return true;
    }
}
