package com.kraken.services.v1;

import com.kraken.dto.requests.v1.TestCaseRequestDTO;
import com.kraken.dto.requests.v1.TestCaseRequestRequestDTO;
import com.kraken.dto.responses.v1.TestCaseRequestResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.*;
import com.kraken.repositories.*;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.kraken.exceptions.BusinessException;

import java.time.LocalDateTime;
import java.util.List;
/**
 * Servicio para la gestión de solicitudes de casos de prueba
 * Implementa la interfaz y proporciona operaciones CRUD (crear, leer, actualizar y eliminar) sobre las solicitudes de casos de prueba,
 * asegurando la persistencia y la correcta asociación con usuarios.

 * Este servicio asegura que las solicitudes de casos de prueba puedan ser gestionadas de manera completa,
 * manteniendo consistencia en los datos y proporcionando DTOs adecuados para la capa de presentación.
 */

@Service
@RequiredArgsConstructor
public class TestCaseRequestService implements TestCaseRequestServiceInterface {

    @Transactional
    public TestCaseRequestResponseDTO finalizeReviewByTestAutomationId(String testAutomationId) {
        try {
            // Buscar la solicitud por testAutomationId (requestId)
            TestCaseRequest request = repository.findByRequestId(testAutomationId)
                .orElseThrow(() -> new ResourceNotFoundException("La solicitud no fue encontrada para el testAutomationId: " + testAutomationId));
            request.setReviewEndDate(LocalDateTime.now());
            repository.save(request);
            return map(request);
        } catch (Exception e) {
            throw new BusinessException("Error al finalizar la revisión por testAutomationId. Reintentar de nuevo. ");
        }
    }

    private final TestCaseRequestRepository repository;
    private final UserRepository userRepository;
    private final SecurityUtils securityUtils;

    private final SectorRepository sectorRepository;
    private final ServiceRepository serviceRepository;

    private final TestTypeRepository testTypeRepository;

    @Override
    @Transactional(readOnly = true)
    public List<TestCaseRequestResponseDTO> getAll() {
        return repository.findAll().stream()
                .map(this::map)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public TestCaseRequestResponseDTO getById(Long id) {
        TestCaseRequest entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Test Case Request not found"));
        return map(entity);
    }

    @Override
    @Transactional
    public TestCaseRequestResponseDTO create(TestCaseRequestRequestDTO request) {
        String createdBy = securityUtils.getCurrentAuthenticatedUser().getId();
        Sector sector = sectorRepository.findById(request.sectorId()).orElseThrow(() -> new ResourceNotFoundException("Sector not found with id: " + request.sectorId()));
        ServiceEntity service = serviceRepository.findById(request.serviceId()) .orElseThrow(() -> new ResourceNotFoundException("Service not found with id: " + request.serviceId()));
        TestCaseRequest entity = TestCaseRequest.builder()
                .requestId(request.requestId())
                .prompt(request.prompt())
                .inputUser(request.inputUser())
                .fileText(request.fileText())
                .output(request.output())
                .error(request.error())
                .modelUsed(request.modelUsed())
                .provider(request.provider())
                .promptTokens(request.promptTokens() != null ? request.promptTokens() : 0)
                .completionTokens(request.completionTokens() != null ? request.completionTokens() : 0)
                .totalTokens(request.totalTokens() != null ? request.totalTokens() : 0)
                .testCasesCount(request.testCasesCount() != null ? request.testCasesCount() : 0)
                .acceptedTestCases(request.acceptedTestCases() != null ? request.acceptedTestCases() : 0)
                .modifiedTestCases(request.modifiedTestCases() != null ? request.modifiedTestCases() : 0)
                .discardedTestCases(request.discardedTestCases() != null ? request.discardedTestCases() : 0)
                .createdBy(createdBy)
                .reviewEndDate(request.reviewEndDate())
                //.sector(sector)
                //.service(service)
                .build();
        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public TestCaseRequestResponseDTO update(Long id, TestCaseRequestRequestDTO request) {
        TestCaseRequest entity = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Test Case Request not found"));

        if (request.requestId() != null) entity.setRequestId(request.requestId());
        if (request.prompt() != null) entity.setPrompt(request.prompt());
        if (request.inputUser() != null) entity.setInputUser(request.inputUser());
        if (request.fileText() != null) entity.setFileText(request.fileText());
        if (request.output() != null) entity.setOutput(request.output());
        if (request.error() != null) entity.setError(request.error());
        if (request.modelUsed() != null) entity.setModelUsed(request.modelUsed());
        if (request.provider() != null) entity.setProvider(request.provider());
        if (request.promptTokens() != null) entity.setPromptTokens(request.promptTokens());
        if (request.completionTokens() != null) entity.setCompletionTokens(request.completionTokens());
        if (request.totalTokens() != null) entity.setTotalTokens(request.totalTokens());
        if (request.testCasesCount() != null) entity.setTestCasesCount(request.testCasesCount());
        if (request.acceptedTestCases() != null) entity.setAcceptedTestCases(request.acceptedTestCases());
        if (request.modifiedTestCases() != null) entity.setModifiedTestCases(request.modifiedTestCases());
        if (request.discardedTestCases() != null) entity.setDiscardedTestCases(request.discardedTestCases());
        // Ignore any attempt to override createdBy via request
        if (request.reviewEndDate() != null) entity.setReviewEndDate(request.reviewEndDate());

        return map(repository.save(entity));
    }

    @Override
    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Test Case Request not found");
        }
        repository.deleteById(id);
    }

    private TestCaseRequestResponseDTO map(TestCaseRequest e) {
        String createdById = e.getCreatedBy();
        String createdByName = resolveCreatedByName(e);
        return new TestCaseRequestResponseDTO(
                e.getId(),
                e.getRequestId(),
                e.getPrompt(),
                e.getInputUser(),
                e.getFileText(),
                e.getOutput(),
                e.getError(),
                e.getModelUsed(),
                e.getProvider(),
                e.getPromptTokens(),
                e.getCompletionTokens(),
                e.getTotalTokens(),
                e.getTestCasesCount(),
                e.getAcceptedTestCases(),
                e.getModifiedTestCases(),
                e.getDiscardedTestCases(),
                createdById,
                createdByName,
                e.getReviewEndDate(),
                e.getCreatedAt(),
                e.getUpdatedAt()
                // e.getSector() != null ? e.getSector().getId() : null,
                // e.getTestType() != null ? e.getTestType().getId(): null,
                // e.getService() != null ? e.getService().getId() : null
        );
    }

    private String resolveCreatedByName(TestCaseRequest entity) {
        if (entity.getUser() != null) {
            return entity.getUser().getDisplayName();
        }
        String createdById = entity.getCreatedBy();
        if (createdById == null || createdById.isBlank()) {
            return null;
        }
        return userRepository.findById(createdById)
                .map(User::getDisplayName)
                .orElse(createdById);
    }

    @Transactional
    public TestCaseRequestResponseDTO createTestCaseRequest (TestCaseRequestDTO requestDTO) {
        //Validamos el tipo de prueba
        TestType testType = testTypeRepository.findById(requestDTO.testTypeId()).orElseThrow(() -> new ResourceNotFoundException("Tipo de prueba no encontrada"));

        //Se crea el caso de prueba con el tipo asignado
        TestCaseRequest testCaseRequest = TestCaseRequest.builder()
                //.attributes(requestDTO.attributes())
                //.testType(testType)
                .build();

        TestCaseRequest saved = repository.save(testCaseRequest);

        return new TestCaseRequestResponseDTO(
                saved.getId(),
                saved.getRequestId(),
                saved.getPrompt(),
                saved.getInputUser(),
                saved.getFileText(),
                saved.getOutput(),
                saved.getError(),
                saved.getModelUsed(),
                saved.getProvider(),
                saved.getPromptTokens(),
                saved.getCompletionTokens(),
                saved.getTotalTokens(),
                saved.getTestCasesCount(),
                saved.getAcceptedTestCases(),
                saved.getModifiedTestCases(),
                saved.getDiscardedTestCases(),
                saved.getCreatedBy(),
                resolveCreatedByName(saved),
                saved.getReviewEndDate(),
                saved.getCreatedAt(),
                saved.getUpdatedAt()
                // saved.getSector() != null ? saved.getSector().getId() : null,
                // saved.getTestType() != null ? saved.getTestType().getId() : null,
                // saved.getService() != null ? saved.getService().getId() : null
        );
    }

    @Transactional
    public TestCaseRequestResponseDTO finalizeReview(Long requestId){
        try {
            TestCaseRequest request = repository.findById(requestId).orElseThrow(()-> new ResourceNotFoundException("La solicitud no fue encontrada"));
            request.setReviewEndDate(LocalDateTime.now());
            repository.save(request);
            return map(request);
        } catch (Exception e) {
            //Se capturan todos los errores y se lanza la excepción controlada.
            throw new BusinessException("Error al finalizar la revisión. Reintentar de nuevo. ");
        }
    }
}
