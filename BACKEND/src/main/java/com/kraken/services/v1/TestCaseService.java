package com.kraken.services.v1;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.dto.requests.v1.TestCaseDiscardRequestDTO;
import com.kraken.dto.requests.v1.TestCaseRequestDTO;
import com.kraken.dto.responses.v1.TestCaseResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.*;
import com.kraken.repositories.*;
import lombok.RequiredArgsConstructor;
import com.kraken.utilities.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import java.time.LocalDateTime;

/**
 * Interfaz de servicio para la gestión de solicitudes de casos de prueba
 * Define el contrato que debe implementar cualquier clase de servicio encargada
 * de manejar las operaciones CRUD sobre las solicitudes de casos de prueba.
 * 
 * Esta interfaz asegura consistencia en la definición de operaciones sobre
 * solicitudes de casos de prueba,
 * separando el contrato de la implementación y facilitando la extensibilidad y
 * el mantenimiento del sistema.
 */

@Service
@RequiredArgsConstructor
public class TestCaseService implements TestCaseServiceInterface {

    private final TestCaseRepository repository;
    private final TestTypeRepository testTypeRepository;
    private final TestStandardTransversalRepository testStandardTransversalRepository;
    private final BusinessSectorRepository businessSectorRepository;
    private final ServiceCatalogRepository serviceCatalogRepository;
    private final UserRepository userRepository;
    private final SecurityUtils securityUtils;
    private final TestCaseRequestRepository testCaseRequestRepository;
    private final TestDiscardHistoryService testDiscardHistoryService;
    private final KnowledgeBaseRecordRepository knowledgeBaseRecordRepository;
    private final ObjectMapper objectMapper;

    private final LibraryApplicationRepository libraryApplicationRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TestCaseResponseDTO> getAll() {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = currentUser.getProfile().getApplication().getId();
        String organizationId = libraryApplicationRepository.findOrganizationIdByLibraryApplicationId(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found for the given application"));
        List<String> libraryApplicationIds = libraryApplicationRepository
                .findLibraryApplicationIdsByOrganizationId(organizationId);
        List<TestCase> testCases = repository.findByLibraryApplicationIdInAndIsApprovedFalseAndDeletedAtIsNull(libraryApplicationIds);
        return testCases.stream().map(this::map).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TestCaseResponseDTO> getAll(String businessSectorId, String testTypeId, String serviceId,
            String testStandardTransversalId, String word) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = currentUser.getProfile().getApplication().getId();
        String organizationId = libraryApplicationRepository.findOrganizationIdByLibraryApplicationId(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found for the given application"));
        List<String> libraryApplicationIds = libraryApplicationRepository
                .findLibraryApplicationIdsByOrganizationId(organizationId);

        Specification<TestCase> spec = (root, cq, cb) -> root.get("libraryApplication").get("id")
                .in(libraryApplicationIds);
    spec = spec.and((root, cq, cb) -> cb.isFalse(root.get("isApproved")));
    spec = spec.and((root, cq, cb) -> cb.isNull(root.get("deletedAt")));

        if (businessSectorId != null && !businessSectorId.isBlank()) {
            Specification<TestCase> s = (root, cq, cb) -> cb.equal(root.get("businessSector").get("id"), businessSectorId);
            spec = spec.and(s);
        }
        if (testTypeId != null && !testTypeId.isBlank()) {
            Specification<TestCase> s = (root, cq, cb) -> cb.equal(root.get("testType").get("id"), testTypeId);
            spec = spec.and(s);
        }
        if (serviceId != null && !serviceId.isBlank()) {
            Specification<TestCase> s = (root, cq, cb) -> cb.equal(root.get("service").get("id"), serviceId);
            spec = spec.and(s);
        }
        if (testStandardTransversalId != null && !testStandardTransversalId.isBlank()) {
            Specification<TestCase> s = (root, cq, cb) -> cb.equal(root.get("testStandardTransversal").get("id"), testStandardTransversalId);
            spec = spec.and(s);
        }

        if (StringUtils.hasText(word)) {
            String pattern = "%" + word.trim().toLowerCase(Locale.ROOT) + "%";
            Specification<TestCase> wordSpec = (root, cq, cb) -> {
                var attributes = root.get("attributes");
                var title = cb.lower(cb.function("COALESCE", String.class,
                        cb.function("JSON_UNQUOTE", String.class,
                                cb.function("JSON_EXTRACT", String.class, attributes, cb.literal("$.title"))),
                        cb.literal("")));
                var description = cb.lower(cb.function("COALESCE", String.class,
                        cb.function("JSON_UNQUOTE", String.class,
                                cb.function("JSON_EXTRACT", String.class, attributes, cb.literal("$.description"))),
                        cb.literal("")));
                return cb.or(cb.like(title, pattern), cb.like(description, pattern));
            };
            spec = (spec == null) ? wordSpec : spec.and(wordSpec);
        }

        List<TestCase> results = (spec == null) ? repository.findAll() : repository.findAll(spec);
        return results.stream().map(this::map).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TestCaseResponseDTO getById(String id) {
        TestCase entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Test Case not found"));
        return map(entity);
    }

    @Override
    @Transactional
    public TestCaseResponseDTO create(TestCaseRequestDTO request) {
        TestCase entity = new TestCase();
        apply(entity, request);
        // Compatibilidad dual: sincronizar identificadores
        entity.syncIds();
        if (entity.getCreatedBy() == null) {
            entity.setCreatedBy(securityUtils.getCurrentAuthenticatedUser());
        }
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public TestCaseResponseDTO update(String id, TestCaseRequestDTO request) {
        TestCase entity = repository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Test Case not found"));
        apply(entity, request);
        // Compatibilidad dual: sincronizar identificadores
        entity.syncIds();
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public void delete(String id) {
        TestCase testCase = findByAnyIdentifier(id);

        // Obtener el usuario actual para discarded_by
        User currentUser = securityUtils.getCurrentAuthenticatedUser();

        // Crear el registro de descarte
        TestCaseDiscardRequestDTO discardRequest = new TestCaseDiscardRequestDTO();
        discardRequest.setTestCaseId(id);
        discardRequest.setOrganizationId(testCase.getLibraryApplication().getOrganizationId());
        discardRequest.setCreatedBy(testCase.getCreatedBy().getId());
        discardRequest
                .setReason("Caso de prueba eliminado manualmente" + " por usuario " + currentUser.getDisplayName());
        discardRequest.setCaseType("STANDARD");
        discardRequest.setStatus("DISCARDED");
        discardRequest.setDiscardedAt(LocalDateTime.now());

        // Crear el registro en el historial de descartes
        testDiscardHistoryService.createDiscardHistory(discardRequest);

        // Eliminación lógica para preservar trazabilidad y evitar reaparición en recargas.
        testCase.setDeletedAt(LocalDateTime.now());
        repository.save(testCase);
    }

    @Override
    @Transactional
    public void deleteWithReason(String id, String reason) {
        TestCase testCase = findByAnyIdentifier(id);

        // Crear el registro de descarte con razón personalizada
        TestCaseDiscardRequestDTO discardRequest = new TestCaseDiscardRequestDTO();
        discardRequest.setTestCaseId(id);
        discardRequest.setOrganizationId(testCase.getLibraryApplication().getOrganizationId());
        discardRequest.setCreatedBy(testCase.getCreatedBy().getId());
        discardRequest.setReason(reason);
        discardRequest.setCaseType("STANDARD");
        discardRequest.setStatus("DISCARDED");
        discardRequest.setDiscardedAt(LocalDateTime.now());

        // Crear el registro en el historial de descartes
        testDiscardHistoryService.createDiscardHistory(discardRequest);

        // Eliminación lógica para preservar trazabilidad y evitar reaparición en recargas.
        testCase.setDeletedAt(LocalDateTime.now());
        repository.save(testCase);
    }

    private TestCase findByAnyIdentifier(String id) {
        return repository.findById(id)
                .or(() -> repository.findByTestAutomationId(id))
                .orElseThrow(() -> new ResourceNotFoundException("Test Case not found"));
    }

    @Override
    @Transactional
    public TestCaseResponseDTO approve(String id) {
        TestCase entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Test Case not found"));
        User approver = securityUtils.getCurrentAuthenticatedUser();
        entity.setApproved(true);
        entity.setApprovedBy(approver);
        entity.setSynced(false);
        entity.setSyncedAt(null);
        entity.setValidationStatus("APPROVED");
        entity.setReady(true);

        TestCase saved = repository.save(entity);
        upsertKnowledgeBaseRecordFromApprovedCase(saved, approver);
        return map(saved);
    }

    @Override
    @Transactional
    public TestCaseResponseDTO disapprove(String id) {
        TestCase entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Test Case not found"));
        entity.setApproved(false);
        entity.setApprovedBy(null);
        entity.setValidationStatus("PENDING_VALIDATION");
        entity.setReady(false);
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public com.fasterxml.jackson.databind.node.ObjectNode recommend(String requestId, int index) {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String currentApplicationId = currentUser.getProfile().getApplication().getId();

        TestCaseRequest tcr = testCaseRequestRepository
            .findByRequestIdAndLibraryApplicationId(requestId, currentApplicationId)
            .orElseThrow(() -> new ResourceNotFoundException("Request no encontrado"));

        String randomId = requestId + "-" + index;
        var mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        var result = mapper.createObjectNode();

        if (repository.existsByRandomId(randomId)) {
            repository.deleteByRandomId(randomId);
            result.put("status", "removed");
            result.put("randomId", randomId);
            return result;
        }

        try {
            com.fasterxml.jackson.databind.JsonNode root = mapper.readTree(tcr.getOutput());

            // El output persistido tiene dos shapes posibles:
            //  - sync/legacy (AiProxyService desenvuelve `output`): {test_cases_output:{...}}
            //  - async F8 (AiJobService persiste el body crudo de n8n): [{output:{test_cases_output:{...}}}]
            // Resolvemos ambos igual que TestCaseRequestFlowService.locateTestCase para que
            // el `index` recibido apunte al mismo caso que ve el frontend.
            com.fasterxml.jackson.databind.JsonNode base = root;
            if (base.isArray() && base.size() > 0 && base.get(0).isObject()) {
                base = base.get(0);
            }
            if (base.has("output") && base.get("output").isObject()) {
                base = base.get("output");
            }

            com.fasterxml.jackson.databind.JsonNode testCasesNode;
            if (base.path("test_cases_output").isObject()) {
                testCasesNode = base.path("test_cases_output").path("test_cases");
            } else {
                // fallback a estructura anterior: {"test_cases": [...]}
                testCasesNode = base.path("test_cases");
            }

            java.util.List<com.fasterxml.jackson.databind.JsonNode> allTestCases = new java.util.ArrayList<>();

            if (testCasesNode.isObject()) {
                // Formato agrupado: { "basic": [...], "alternative": [...], "exceptional": [...] }.
                // Aplanar en el MISMO orden que flattenGroupedCases del frontend
                // (basic, alternative, exceptional) y luego cualquier grupo extra,
                // para que el `index` recibido apunte al caso correcto.
                final com.fasterxml.jackson.databind.JsonNode groupedNode = testCasesNode;
                java.util.List<String> groupOrder = new java.util.ArrayList<>(
                        java.util.Arrays.asList("basic", "alternative", "exceptional"));
                groupedNode.fieldNames().forEachRemaining(fieldName -> {
                    if (!groupOrder.contains(fieldName)) {
                        groupOrder.add(fieldName);
                    }
                });
                for (String group : groupOrder) {
                    com.fasterxml.jackson.databind.JsonNode arr = groupedNode.get(group);
                    if (arr != null && arr.isArray()) {
                        arr.forEach(allTestCases::add);
                    }
                }
            } else if (testCasesNode.isArray()) {
                // Formato anterior: array plano
                testCasesNode.forEach(allTestCases::add);
            }

            if (index < 0 || index >= allTestCases.size()) {
                throw new IllegalArgumentException("Index out of bounds for test_cases");
            }
            com.fasterxml.jackson.databind.JsonNode selected = allTestCases.get(index);

            TestCase entity = new TestCase();
            entity.setRandomId(randomId);
            entity.setAttributes(selected.toString());

            // set test_type_id if present in selected
            String testTypeCode = selected.hasNonNull("test_type") ? selected.get("test_type").asText(null) : null;
            if (testTypeCode != null && !testTypeCode.isBlank()) {
                testTypeRepository.findByName(testTypeCode).ifPresent(entity::setTestType);
            }

            // set created_by as the current authenticated user
            entity.setCreatedBy(securityUtils.getCurrentAuthenticatedUser());

            String bsSlug = selected.path("business_sector").asText(null);
            if (bsSlug != null && !bsSlug.isBlank()) {
                businessSectorRepository.findBySlug(bsSlug)
                        .ifPresent(entity::setBusinessSector);
            }

            entity.setApproved(false);
            entity.setApprovedBy(null);
            entity.setValidationStatus("PENDING_VALIDATION");

            entity.setLibraryApplication(currentUser.getProfile().getApplication());

            TestCase saved = repository.save(entity);
            result.put("status", "recommended");
            result.put("id", saved.getRandomId() != null ? saved.getRandomId() : saved.getTestAutomationId());
            result.put("randomId", randomId);
            return result;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new RuntimeException("Invalid output JSON in TestCaseRequest", e);
        }
    }

    private void apply(TestCase entity, TestCaseRequestDTO r) {
        if (r.randomId() != null)
            entity.setRandomId(r.randomId());
        if (r.attributes() != null)
            entity.setAttributes(r.attributes());

        if (r.testTypeId() != null) {
            TestType tt = testTypeRepository.findById(r.testTypeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Test Type not found"));
            entity.setTestType(tt);
        }

        if (r.testStandardTransversalId() != null && r.testStandardTransversalId() > 0) {
            TestStandardTransversal tst = testStandardTransversalRepository.findById(r.testStandardTransversalId())
                    .orElseThrow(() -> new ResourceNotFoundException("Test Standard Transversal not found"));
            entity.setTestStandardTransversal(tst);
        } else {
            entity.setTestStandardTransversal(null);
        }

        if (r.businessSectorId() != null) {
            BusinessSector bs = businessSectorRepository.findById(r.businessSectorId())
                    .orElseThrow(() -> new ResourceNotFoundException("Business Sector not found"));
            entity.setBusinessSector(bs);
        }

        if (r.serviceId() != null) {
            ServiceCatalog sc = serviceCatalogRepository.findById(r.serviceId())
                    .orElseThrow(() -> new ResourceNotFoundException("Service not found"));
            entity.setService(sc);
        }

        if (r.isApproved() != null)
            entity.setApproved(r.isApproved());
        if (r.approvedById() != null) {
            User approvedBy = userRepository.findById(r.approvedById())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found (approvedBy)"));
            entity.setApprovedBy(approvedBy);
        }
        if (r.isSynced() != null)
            entity.setSynced(r.isSynced());
        if (r.syncedAt() != null)
            entity.setSyncedAt(r.syncedAt());
        // createdBy is set in create() via SecurityUtils; do not allow overriding via
        // request
    }

    @Override
    @Transactional(readOnly = true)
    public List<TestCaseResponseDTO> getAllTestCases() {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = currentUser.getProfile().getApplication().getId();

        String organizationId = libraryApplicationRepository.findOrganizationIdByLibraryApplicationId(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Organization not found for the given application"));

        List<String> libraryApplicationIds = libraryApplicationRepository
                .findLibraryApplicationIdsByOrganizationId(organizationId);

        List<TestCase> testCases = repository.findByLibraryApplicationIdInAndIsApprovedFalseAndDeletedAtIsNull(libraryApplicationIds);

        return testCases.stream()
                .map(this::map)
                .collect(Collectors.toList());
    }

    private void upsertKnowledgeBaseRecordFromApprovedCase(TestCase testCase, User approver) {
        KnowledgeBaseRecord kbRecord = knowledgeBaseRecordRepository
                .findFirstBySourceTestCaseIdAndDeletedAtIsNull(testCase.getRandomId())
                .orElseGet(KnowledgeBaseRecord::new);

        JsonNode attributes = parseAttributes(testCase.getAttributes());
        kbRecord.setSourceTestCaseId(testCase.getRandomId());
        kbRecord.setSector(resolveSector(testCase, attributes));
        kbRecord.setService(resolveService(testCase, attributes));
        kbRecord.setFlow(resolveFlow(testCase, attributes));
        kbRecord.setTitle(resolveTitle(testCase, attributes));
        kbRecord.setDescription(resolveDescription(attributes));
        kbRecord.setDetail(resolveDetail(attributes));
        kbRecord.setTestType(resolveTestType(testCase, attributes));
        kbRecord.setTestStandardTransversal(resolveStandard(testCase, attributes));
        kbRecord.setOutputTypeFormat(firstNonBlank(readText(attributes, "output_type_format"), "structured"));
        kbRecord.setApprove(true);
        kbRecord.setApprovedBy(approver != null ? approver.getId() : null);
        kbRecord.setSynced(false);
        kbRecord.setSyncedAt(null);
        kbRecord.setDeletedAt(null);

        knowledgeBaseRecordRepository.save(kbRecord);
    }

    private JsonNode parseAttributes(String attributesJson) {
        if (!StringUtils.hasText(attributesJson)) {
            return null;
        }
        try {
            return objectMapper.readTree(attributesJson);
        } catch (Exception ex) {
            return null;
        }
    }

    private String resolveSector(TestCase testCase, JsonNode attributes) {
        return firstNonBlank(
                testCase.getBusinessSector() != null ? testCase.getBusinessSector().getName() : null,
                readText(attributes, "business_sector"),
                readText(attributes, "sector"),
                "General"
        );
    }

    private String resolveService(TestCase testCase, JsonNode attributes) {
        return firstNonBlank(
                testCase.getService() != null ? testCase.getService().getName() : null,
                readText(attributes, "service"),
                readText(attributes, "servicio"),
                "General"
        );
    }

    private String resolveFlow(TestCase testCase, JsonNode attributes) {
        return firstNonBlank(
                testCase.getTestStandardTransversal() != null ? testCase.getTestStandardTransversal().getName() : null,
                readText(attributes, "flow"),
                readText(attributes, "flujo"),
                "General"
        );
    }

    private String resolveTitle(TestCase testCase, JsonNode attributes) {
        return firstNonBlank(
                readText(attributes, "title"),
                readText(attributes, "name"),
                "Caso de prueba " + testCase.getRandomId()
        );
    }

    private String resolveDescription(JsonNode attributes) {
        return firstNonBlank(
                readText(attributes, "description"),
                readText(attributes, "summary"),
                ""
        );
    }

    private String resolveDetail(JsonNode attributes) {
        String detail = readText(attributes, "detail");
        if (StringUtils.hasText(detail)) {
            return detail;
        }

        String gherkin = readText(attributes, "gherkin");
        if (StringUtils.hasText(gherkin)) {
            return gherkin;
        }

        JsonNode steps = attributes != null ? attributes.get("steps") : null;
        if (steps != null && steps.isArray() && steps.size() > 0) {
            StringBuilder sb = new StringBuilder();
            for (JsonNode step : steps) {
                String action = readText(step, "action");
                String expected = readText(step, "expected_result");
                if (StringUtils.hasText(action) || StringUtils.hasText(expected)) {
                    if (sb.length() > 0) {
                        sb.append("\n");
                    }
                    sb.append("- ").append(firstNonBlank(action, "(sin acción)"));
                    if (StringUtils.hasText(expected)) {
                        sb.append(" => ").append(expected);
                    }
                }
            }
            if (sb.length() > 0) {
                return sb.toString();
            }
        }

        return resolveDescription(attributes);
    }

    private String resolveTestType(TestCase testCase, JsonNode attributes) {
        return firstNonBlank(
                testCase.getTestType() != null ? testCase.getTestType().getName() : null,
                readText(attributes, "test_type"),
                "functional"
        );
    }

    private String resolveStandard(TestCase testCase, JsonNode attributes) {
        return firstNonBlank(
                testCase.getTestStandardTransversal() != null ? testCase.getTestStandardTransversal().getName() : null,
                readText(attributes, "test_standard_transversal"),
                "N/A"
        );
    }

    private String readText(JsonNode node, String field) {
        if (node == null || field == null || field.isBlank()) {
            return null;
        }
        JsonNode value = node.get(field);
        if (value == null || value.isNull()) {
            return null;
        }
        String text = value.asText();
        return StringUtils.hasText(text) ? text.trim() : null;
    }

    private String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (StringUtils.hasText(value)) {
                return value.trim();
            }
        }
        return null;
    }
    // public List<TestCaseResponseDTO> getAllTestCases() {
    // // Obtener el usuario actual y su aplicación
    // User currentUser = securityUtils.getCurrentAuthenticatedUser();
    // String applicationId = currentUser.getProfile().getApplication().getId();

    // // Obtener los casos de prueba filtrados por la aplicación
    // List<TestCase> testCases =
    // repository.findByLibraryApplication_IdAndDeletedAtIsNull(applicationId);

    // // Mapear los casos de prueba a DTOs
    // return testCases.stream()
    // .map(this::map)
    // .collect(Collectors.toList());
    // }

    private TestCaseResponseDTO map(TestCase e) {
        User approvedBy = e.getApprovedBy();
        User createdBy = e.getCreatedBy();
        LibraryApplication libraryApp = e.getLibraryApplication();
        // Validación defensiva y logging
        if (createdBy == null || libraryApp == null) {
            System.err.println("[ERROR] TestCase con randomId=" + e.getRandomId() + " tiene campos críticos nulos: "
                + (createdBy == null ? "createdBy " : "")
                + (libraryApp == null ? "libraryApplication" : ""));
            throw new IllegalStateException("TestCase con randomId=" + e.getRandomId() + " tiene campos críticos nulos");
        }
        // Compatibilidad dual: exponer ambos identificadores
        return new TestCaseResponseDTO(
            (e.getRandomId() != null && !e.getRandomId().isBlank()) ? e.getRandomId() : (e.getTestAutomationId() != null ? e.getTestAutomationId() : null),
            e.getRandomId(),
            e.getTestAutomationId(),
            e.getAttributes(),
            e.getTestType() != null ? String.valueOf(e.getTestType().getId()) : null,
            e.getTestStandardTransversal() != null ? String.valueOf(e.getTestStandardTransversal().getId()) : null,
            e.getBusinessSector() != null ? String.valueOf(e.getBusinessSector().getId()) : null,
            e.getService() != null ? String.valueOf(e.getService().getId()) : null,
            e.isApproved(),
            approvedBy != null ? String.valueOf(approvedBy.getId()) : null,
            createdBy != null ? String.valueOf(createdBy.getId()) : null,
            createdBy != null ? createdBy.getDisplayName() : null,
            e.isSynced(),
            e.getSyncedAt(),
            e.getCreatedAt(),
            e.getUpdatedAt(),
            libraryApp != null ? String.valueOf(libraryApp.getId()) : null);
    }
}
