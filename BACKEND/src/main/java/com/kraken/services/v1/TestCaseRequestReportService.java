package com.kraken.services.v1;

import com.kraken.dto.responses.v1.TestCaseRequestResponseDTO;
import com.kraken.models.TestCaseRequest;
import com.kraken.models.User;
import com.kraken.repositories.TestCaseRequestRepository;
import com.kraken.repositories.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import com.kraken.repositories.LibraryApplicationRepository;
import com.kraken.utilities.SecurityUtils;
import com.kraken.exceptions.ResourceNotFoundException;

/**
 * Servicio para la generación de reportes de solicitudes de casos de prueba
 * Implementa la interfaz y proporciona operaciones de negocio orientadas a la obtención de métricas de efectividad y calidad de las solicitudes
 * de casos de prueba en un rango de fechas determinado.

 * Este servicio asegura que las solicitudes de casos de prueba puedan ser consultadas y reportadas de manera consistente, proporcionando métricas de efectividad y calidad basadas en los datos
 * almacenados en el sistema.
 */
@Service
@RequiredArgsConstructor
public class TestCaseRequestReportService implements TestCaseRequestReportServiceInterface {

    private final TestCaseRequestRepository repository;
    private final UserRepository userRepository;
    private final LibraryApplicationRepository libraryApplicationRepository;
    private final SecurityUtils securityUtils;

    @Override
    @Transactional(readOnly = true)
    public List<TestCaseRequestResponseDTO> getEffectiveness(LocalDate from, LocalDate to, String createdBy) {
        return fetch(from, to, createdBy).stream().map(this::map).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TestCaseRequestResponseDTO> getQuality(LocalDate from, LocalDate to, String createdBy) {
        return fetch(from, to, createdBy).stream().map(this::map).toList();
    }

    private List<TestCaseRequest> fetch(LocalDate from, LocalDate to, String createdBy) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.atTime(LocalTime.MAX);

        // Obtener aplicaciones de la organización del usuario actual
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = currentUser.getProfile().getApplication().getId();
        String organizationId = libraryApplicationRepository.findOrganizationIdByLibraryApplicationId(applicationId)
            .orElseThrow(() -> new ResourceNotFoundException("Organization not found for the given application"));
        List<String> libraryApplicationIds = libraryApplicationRepository
            .findLibraryApplicationIdsByOrganizationId(organizationId);

        // Filtrar por aplicaciones de la organización
        List<TestCaseRequest> requests = repository.findByLibraryApplicationIdInAndCreatedAtBetween(libraryApplicationIds, start, end);

        // Filtrar por createdBy si se pasa
        if (createdBy != null && !createdBy.isBlank()) {
            String createdByLower = createdBy.toLowerCase();
            requests = requests.stream()
                .filter(r -> r.getUser() != null && r.getUser().getUsername() != null && r.getUser().getUsername().toLowerCase().contains(createdByLower))
                .toList();
        }
        return requests;
    }

    private TestCaseRequestResponseDTO map(TestCaseRequest e) {
        String createdById = e.getCreatedBy();
        String createdByName = resolveCreatedByName(e);
        return TestCaseRequestResponseDTO.builder()
            .id(e.getId())
            .requestId(e.getRequestId())
            .prompt(e.getPrompt())
            .inputUser(e.getInputUser())
            .fileText(e.getFileText())
            .output(e.getOutput())
            .error(e.getError())
            .modelUsed(e.getModelUsed())
            .provider(e.getProvider())
            .promptTokens(e.getPromptTokens())
            .completionTokens(e.getCompletionTokens())
            .totalTokens(e.getTotalTokens())
            .testCasesCount(e.getTestCasesCount())
            .acceptedTestCases(e.getAcceptedTestCases())
            .modifiedTestCases(e.getModifiedTestCases())
            .discardedTestCases(e.getDiscardedTestCases())
            .createdById(createdById)
            .createdBy(createdByName)
            .reviewEndDate(e.getReviewEndDate())
            .createdAt(e.getCreatedAt())
            .updatedAt(e.getUpdatedAt())
            .build();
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
}
