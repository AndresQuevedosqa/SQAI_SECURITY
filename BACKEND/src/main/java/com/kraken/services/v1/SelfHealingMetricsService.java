package com.kraken.services.v1;

import com.kraken.dto.responses.v1.SelfHealingMetricsResponseDTO;
import com.kraken.repositories.SelfHealingEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class SelfHealingMetricsService {

    private final SelfHealingEventRepository selfHealingEventRepository;

    @Value("${selfhealing.metrics.minutes-saved-per-success:5}")
    private int minutesSavedPerSuccess;

    @Transactional(readOnly = true)
    public SelfHealingMetricsResponseDTO getMetrics(String organizationId,
                                                    LocalDate fromDate,
                                                    LocalDate toDate) {
        LocalDateTime fromDateTime = fromDate == null ? null : fromDate.atStartOfDay();
        LocalDateTime toDateTimeExclusive = toDate == null ? null : toDate.plusDays(1).atStartOfDay();

        long totalEvents = selfHealingEventRepository.countByOrganizationInRange(
                organizationId,
                fromDateTime,
                toDateTimeExclusive);

        long successfulEvents = selfHealingEventRepository.countSuccessfulByOrganizationInRange(
                organizationId,
                fromDateTime,
                toDateTimeExclusive);

        long correctedScripts = selfHealingEventRepository.countDistinctCorrectedScriptsByOrganizationInRange(
                organizationId,
                fromDateTime,
                toDateTimeExclusive);

        double successRate = totalEvents == 0
                ? 0.0d
                : round((successfulEvents * 100.0d) / totalEvents, 2);

        long savedMinutes = successfulEvents * Math.max(minutesSavedPerSuccess, 1);
        double savedHours = round(savedMinutes / 60.0d, 2);

        return new SelfHealingMetricsResponseDTO(
                totalEvents,
                successfulEvents,
                successRate,
                correctedScripts,
                savedMinutes,
                savedHours);
    }

    private double round(double value, int scale) {
        return BigDecimal.valueOf(value)
                .setScale(scale, RoundingMode.HALF_UP)
                .doubleValue();
    }
}