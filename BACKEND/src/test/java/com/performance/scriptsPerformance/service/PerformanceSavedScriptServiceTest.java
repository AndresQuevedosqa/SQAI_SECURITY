package com.performance.scriptsPerformance.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.repositories.UserRepository;
import com.performance.scriptsPerformance.dto.PerformanceParentScriptModelDto;
import com.performance.scriptsPerformance.dto.PerformanceParentScriptViewDto;
import com.performance.scriptsPerformance.entity.PerformanceSavedScript;
import com.performance.scriptsPerformance.entity.PerformanceScript;
import com.performance.scriptsPerformance.repository.PerformanceSavedScriptRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptAssertionRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptExtractorRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptVariableRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PerformanceSavedScriptServiceTest {

    @Mock
    private PerformanceSavedScriptRepository savedScriptRepository;
    @Mock
    private PerformanceScriptRepository scriptRepository;
    @Mock
    private PerformanceScriptStepRepository stepRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private PerformanceScriptAssertionRepository assertionRepository;
    @Mock
    private PerformanceScriptExtractorRepository extractorRepository;
    @Mock
    private PerformanceScriptVariableRepository variableRepository;
    @Mock
    private PerformanceScriptService scriptService;

    private PerformanceSavedScriptService service;

    @BeforeEach
    void setUp() {
        service = new PerformanceSavedScriptService(
            savedScriptRepository,
            scriptRepository,
            stepRepository,
            userRepository,
            assertionRepository,
            extractorRepository,
            variableRepository,
            scriptService,
            new ObjectMapper().findAndRegisterModules()
        );
    }

    @Test
    void should_reuseExistingSavedScript_whenSavingSameScriptMultipleTimes() {
        String scriptId = "script-1";
        String organizationId = "org-1";
        String currentUserId = "user-1";
        LocalDateTime firstCreatedAt = LocalDateTime.of(2026, 5, 19, 10, 0);

        PerformanceScript script = PerformanceScript.builder()
            .id(scriptId)
            .organizationId(organizationId)
            .name("Demo script")
            .scriptType("HTTP")
            .build();

        PerformanceSavedScript existing = PerformanceSavedScript.builder()
            .id("saved-1")
            .scriptId(scriptId)
            .organizationId(organizationId)
            .createdBy(currentUserId)
            .isFinalized(false)
            .variablesJson("{}")
            .createdAt(firstCreatedAt)
            .updatedAt(firstCreatedAt)
            .build();

        when(scriptRepository.findActiveById(scriptId)).thenReturn(Optional.of(script));
        when(stepRepository.findByScriptIdOrderByStepOrder(anyString())).thenReturn(List.of());
        when(savedScriptRepository.findTopByScriptIdAndOrganizationIdOrderByCreatedAtDesc(scriptId, organizationId))
            .thenReturn(null)
            .thenReturn(existing);

        when(savedScriptRepository.save(any(PerformanceSavedScript.class))).thenAnswer(invocation -> {
            PerformanceSavedScript saved = invocation.getArgument(0);
            if (saved.getId() == null) {
                saved.setId(UUID.randomUUID().toString());
            }
            if (saved.getCreatedAt() == null) {
                saved.setCreatedAt(firstCreatedAt);
            }
            saved.setUpdatedAt(firstCreatedAt.plusMinutes(1));
            return saved;
        });

        PerformanceParentScriptViewDto firstRequest = PerformanceParentScriptViewDto.builder()
            .id(scriptId)
            .name("Snapshot 1")
            .scriptType("HTTP")
            .scriptModel(PerformanceParentScriptModelDto.builder()
                .protocol("http")
                .requests(List.of())
                .variables(List.of())
                .dataFiles(List.of())
                .build())
            .build();

        PerformanceParentScriptViewDto secondRequest = PerformanceParentScriptViewDto.builder()
            .id(scriptId)
            .name("Snapshot 2")
            .scriptType("HTTP")
            .scriptModel(PerformanceParentScriptModelDto.builder()
                .protocol("http")
                .requests(List.of())
                .variables(List.of())
                .dataFiles(List.of())
                .build())
            .build();

        PerformanceParentScriptViewDto first = service.saveScript(scriptId, firstRequest, organizationId, currentUserId);
        PerformanceParentScriptViewDto second = service.saveScript(scriptId, secondRequest, organizationId, currentUserId);

        assertNotNull(first.getCreatedAt());
        assertEquals(firstCreatedAt, second.getCreatedAt());
        assertEquals("Snapshot 2", second.getName());
        assertEquals(scriptId, second.getId());
    }
}
