package com.kraken.services.v1;

import com.kraken.dto.responses.v1.DashboardStatsResponseDTO;
import com.kraken.dto.responses.v1.HistoricalStatsDTO;
import com.kraken.dto.responses.v1.HourlyExecutionStatsDTO;
import com.kraken.dto.responses.v1.PlatformStatsDTO;
import com.kraken.models.User;
import com.kraken.repositories.TestAutomationExecutionRepository;
import com.kraken.repositories.TestAutomationRepository;
import lombok.RequiredArgsConstructor;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import com.kraken.utilities.SecurityUtils;
/**
 * Servicio para la gestión de estadísticas del tablero de control (Dashboard).
 * Implementa la interfaz y proporciona operaciones
 * de negocio relacionadas con el análisis de casos de prueba automatizados y sus ejecuciones, ofreciendo métricas y estadísticas para el usuario autenticado.
 * Este servicio actúa como puente entre la capa de repositorios y los controladores, encapsulando la lógica de negocio para la generación de métricas y estadísticas
 * que alimentan el tablero de control de la aplicación.
 */

@Service
@RequiredArgsConstructor
public class DashboardService implements DashboardServiceInterface {
    private final SecurityUtils securityUtils;
    private final TestAutomationRepository testAutomationRepository;
    private final TestAutomationExecutionRepository executionRepository;

    @Override
    public DashboardStatsResponseDTO getTestCasesStatistics() {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = currentUser.getProfile().getApplication().getId();
        long total = testAutomationRepository.countByApplicationId(applicationId);
        long passed = testAutomationRepository.sumPassedTestAutomationsByApplication(applicationId);
        long failed = testAutomationRepository.sumFailedTestAutomationsByApplication(applicationId);
        
        double successRate = total > 0 ? (double) passed / total * 100 : 0;

        return DashboardStatsResponseDTO.builder()
                .totalTestCases(total)
                .passedTestCases(passed)
                .failedTestCases(failed)
                .successRate(Math.round(successRate * 100) / 100.0) // Round to 2 decimal places
                .build();
    }

    @Override
    public List<HourlyExecutionStatsDTO> getHourlyExecutionStats() {
        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = currentUser.getProfile().getApplication().getId();
        return executionRepository.findHourlyExecutionStats(applicationId).stream()
            .map(h -> new HourlyExecutionStatsDTO(
                h.getHour(),
                h.getPassed(),
                h.getFailed(),
                h.getPending()))
            .collect(Collectors.toList());
    }

    @Override
        public List<HistoricalStatsDTO> getHistoricalStats(int monthsBack) {
            LocalDateTime startDate = LocalDateTime.now().minus(monthsBack, ChronoUnit.MONTHS);
            User currentUser = securityUtils.getCurrentAuthenticatedUser();
            String applicationId = currentUser.getProfile().getApplication().getId();
            return executionRepository.findHistoricalStats(startDate, applicationId).stream()
                .map(h -> new HistoricalStatsDTO(
                    h.getDate(),
                    h.getPassed(),
                    h.getFailed(),
                    h.getPending()))
                .collect(Collectors.toList());
        }

        @Override
    public List<PlatformStatsDTO> getPlatformStats(int year, Integer month) {

        User currentUser = securityUtils.getCurrentAuthenticatedUser();
        String applicationId = currentUser.getProfile().getApplication().getId();


        LocalDateTime startDate;
        LocalDateTime endDate;

        if (month != null) {
            startDate = java.time.LocalDateTime.of(year, month, 1, 0, 0);
            endDate = startDate.plusMonths(1);
        } else {
            startDate = java.time.LocalDateTime.of(year, 1, 1, 0, 0);
            endDate = startDate.plusYears(1);
        }

        return executionRepository
            .findPlatformStats(startDate, endDate, applicationId)
            .stream()
            .map(p -> new PlatformStatsDTO(
                p.getType(),
                p.getTotal(),
                p.getDate() != null ? ((java.sql.Date) p.getDate()).toLocalDate().atStartOfDay() : null
            ))
            .collect(java.util.stream.Collectors.toList());
    }
}
