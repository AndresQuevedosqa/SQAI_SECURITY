package com.kraken.services.v1;

import com.kraken.dto.requests.v1.SelfHealingExecutionRecordRequestDTO;
import com.kraken.dto.responses.v1.SelfHealingExecutionRecordResponseDTO;
import com.kraken.exceptions.ResourceNotFoundException;
import com.kraken.models.SelfHealingExecution;
import com.kraken.models.SelfHealingExecution.SelfHealingStatus;
import com.kraken.models.TestAutomation;
import com.kraken.models.TestAutomationExecution;
import com.kraken.repositories.SelfHealingExecutionRepository;
import com.kraken.repositories.TestAutomationExecutionRepository;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class SelfHealingExecutionRecordService implements SelfHealingExecutionRecordServiceInterface {

    private final SelfHealingExecutionRepository selfHealingExecutionRepository;
    private final TestAutomationExecutionRepository testAutomationExecutionRepository;
    private final SecurityUtils securityUtils;

    @Override
    @Transactional
    public SelfHealingExecutionRecordResponseDTO createRecord(SelfHealingExecutionRecordRequestDTO request) {
        TestAutomationExecution execution = testAutomationExecutionRepository.findById(request.getExecutionId())
                .orElseThrow(() -> new ResourceNotFoundException(
                "TestAutomationExecution", "id", request.getExecutionId()));

        if (execution.getTestAutomation() == null) {
            throw new ResourceNotFoundException("TestAutomation", "executionId", request.getExecutionId());
        }

        String currentUserId = securityUtils.getCurrentAuthenticatedUser().getId();
        String testAutomationId = execution.getTestAutomation().getId();

        SelfHealingExecution entity = SelfHealingExecution.builder()
            .executionId(testAutomationId)
                .testAutomationExecutionId(execution.getId())
                .userId(currentUserId)
                .status(request.getStatus())
                .report(request.getReport())
                .locatorsOld(request.getLocatorsOld())
                .locatorsNew(request.getLocatorsNew())
                .build();

        SelfHealingExecution saved = selfHealingExecutionRepository.save(entity);
        return mapToDTO(saved);
    }

    @Override
    @Transactional
    public SelfHealingExecutionRecordResponseDTO createAutomaticRecord(String executionId,
                                                                      String userId,
                                                                      SelfHealingStatus status,
                                                                      String report,
                                                                      List<String> locatorsOld,
                                                                      List<String> locatorsNew) {
        TestAutomationExecution execution = testAutomationExecutionRepository.findById(executionId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "TestAutomationExecution", "id", executionId));

        if (execution.getTestAutomation() == null) {
            throw new ResourceNotFoundException("TestAutomation", "executionId", executionId);
        }

        TestAutomation testAutomation = execution.getTestAutomation();

        String createdBy = testAutomation.getUser() != null ? testAutomation.getUser().getId() : null;
        String effectiveUserId = (userId == null || userId.isBlank()) ? createdBy : userId;

        List<String> sanitizedOld = locatorsOld == null ? List.of() : new ArrayList<>(locatorsOld);
        List<String> sanitizedNew = locatorsNew == null ? List.of() : new ArrayList<>(locatorsNew);

        if (sanitizedOld.isEmpty() && sanitizedNew.isEmpty()) {
            return null;
        }

        SelfHealingExecution entity = SelfHealingExecution.builder()
        .executionId(testAutomation.getId())
            .testAutomationExecutionId(execution.getId())
                .userId(effectiveUserId)
                .status(status)
                .report(report)
                .locatorsOld(sanitizedOld)
                .locatorsNew(sanitizedNew)
                .build();

        SelfHealingExecution saved = selfHealingExecutionRepository.save(entity);
        return mapToDTO(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SelfHealingExecutionRecordResponseDTO> getByExecutionId(String executionId) {
        return selfHealingExecutionRepository
            .findByTestAutomationExecutionIdOrderByExecutedAtDesc(executionId)
                .stream()
                .map(this::mapToDTO)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public SelfHealingExecutionRecordResponseDTO getById(String id) {
        SelfHealingExecution entity = selfHealingExecutionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("SelfHealingExecution", "id", id));
        return mapToDTO(entity);
    }

    private SelfHealingExecutionRecordResponseDTO mapToDTO(SelfHealingExecution entity) {
        return SelfHealingExecutionRecordResponseDTO.builder()
                .id(entity.getId())
                .userId(entity.getUserId())
                .userUsername(entity.getUser() != null ? entity.getUser().getUsername() : null)
                .status(entity.getStatus())
                .executedAt(entity.getExecutedAt())
                .report(entity.getReport())
                .locatorsOld(entity.getLocatorsOld())
                .locatorsNew(entity.getLocatorsNew())
                .executionId(entity.getTestAutomationExecutionId() != null
                    ? entity.getTestAutomationExecutionId()
                    : entity.getExecutionId())
                .build();
    }
}
