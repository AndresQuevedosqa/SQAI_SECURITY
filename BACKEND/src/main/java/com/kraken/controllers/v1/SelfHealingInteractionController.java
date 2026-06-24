package com.kraken.controllers.v1;

import com.kraken.annotations.RequirePermission;
import com.kraken.core.engine.EngineExecutor;
import com.kraken.core.engine.selfhealing.HealeniumResponseAdapter;
import com.kraken.core.engine.selfhealing.SelfHealingPauseContext;
import com.kraken.core.engine.selfhealing.SelfHealingPauseService;
import com.kraken.dto.requests.v1.SelfHealingManualSelectionRequestDTO;
import com.kraken.dto.responses.v1.HealedLocatorDTO;
import com.kraken.dto.responses.v1.SelfHealingPauseStatusResponseDTO;
import com.kraken.dto.responses.v1.SelfHealingResultDTO;
import com.kraken.enums.Permission;
import com.kraken.enums.SelfHealingConstants;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;
import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@RestController
@RequestMapping("/api/v1/self-healing/executions")
@RequiredArgsConstructor
public class SelfHealingInteractionController {

    private final SelfHealingPauseService selfHealingPauseService;
    private final HealeniumResponseAdapter healeniumResponseAdapter;
    private final EngineExecutor engineExecutor;

    @GetMapping("/{executionId}/pause-status")
    @RequirePermission(Permission.AUTOMATIONS_EXECUTE)
    public ResponseEntity<SelfHealingPauseStatusResponseDTO> getPauseStatus(@PathVariable String executionId) {
        return selfHealingPauseService.getPause(executionId)
                .map(ctx -> ResponseEntity.ok(SelfHealingPauseStatusResponseDTO.builder()
                        .executionId(ctx.getExecutionId())
                        .paused(!ctx.isResolved())
                        .reason(ctx.getReason())
                        .pausedAt(ctx.getPausedAt())
                        .pendingSelection(ctx.getPendingSelection())
                        .build()))
                .orElseGet(() -> ResponseEntity.ok(SelfHealingPauseStatusResponseDTO.builder()
                        .executionId(executionId)
                        .paused(false)
                        .build()));
    }

    @PostMapping("/{executionId}/select-manual")
    @RequirePermission(Permission.AUTOMATIONS_EXECUTE)
    public ResponseEntity<SelfHealingResultDTO> selectManualAndResume(
            @PathVariable String executionId,
            @Valid @RequestBody SelfHealingManualSelectionRequestDTO request) {

        SelfHealingPauseContext context = selfHealingPauseService.getPause(executionId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND,
                        "No existe contexto de pausa para la ejecución indicada"));

        if (context.isResolved()) {
            throw new ResponseStatusException(CONFLICT,
                    "La ejecución ya no está en estado de pausa");
        }

        SelfHealingResultDTO current = context.getPendingSelection();
        if (current == null) {
            throw new ResponseStatusException(CONFLICT,
                    "No hay selección pendiente de self-healing para esta ejecución");
        }

        SelfHealingResultDTO selected = healeniumResponseAdapter.applyManualSelection(
                current,
                request.getTipo(),
                request.getValor());

        selfHealingPauseService.pause(
                context.getExecutionId(),
                context.getTestAutomationId(),
                context.getReason(),
                selected);

        engineExecutor.resumeExecutionAfterSelfHealingSelection(
                context.getExecutionId(),
                context.getTestAutomationId());

        return ResponseEntity.ok(selected);
    }

    @PostMapping("/{executionId}/select-ai")
    @RequirePermission(Permission.AUTOMATIONS_EXECUTE)
    public ResponseEntity<SelfHealingResultDTO> selectAiAndResume(@PathVariable String executionId) {

        SelfHealingPauseContext context = selfHealingPauseService.getPause(executionId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND,
                        "No existe contexto de pausa para la ejecución indicada"));

        if (context.isResolved()) {
            throw new ResponseStatusException(CONFLICT,
                    "La ejecución ya no está en estado de pausa");
        }

        SelfHealingResultDTO current = context.getPendingSelection();
        if (current == null || current.getAlternativas() == null || current.getAlternativas().isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST,
                    "No hay alternativas disponibles para selección por IA");
        }

        List<HealedLocatorDTO> alternativas = current.getAlternativas();
        HealedLocatorDTO top = alternativas.get(0);

        Integer score = top.getScoreConfianza();
        SelfHealingResultDTO selected = SelfHealingResultDTO.builder()
                .locatorOriginal(current.getLocatorOriginal())
                .alternativas(alternativas)
                .locatorSeleccionado(top)
                .source(SelfHealingConstants.SOURCE_AI)
                .nivelConfianza(buildConfidenceLevel(score))
                .requiereValidacion(requiresValidation(score))
                .estrategia(current.getEstrategia())
                .build();

        selfHealingPauseService.pause(
                context.getExecutionId(),
                context.getTestAutomationId(),
                context.getReason(),
                selected);

        engineExecutor.resumeExecutionAfterSelfHealingSelection(
                context.getExecutionId(),
                context.getTestAutomationId());

        return ResponseEntity.ok(selected);
    }

    private String buildConfidenceLevel(Integer score) {
        if (score == null) {
            return "bajo";
        }
        if (score >= 85) {
            return "alto";
        }
        if (score >= 70) {
            return "medio";
        }
        return "bajo";
    }

    private boolean requiresValidation(Integer score) {
        if (score == null) {
            return true;
        }
        return score < 85;
    }
}
