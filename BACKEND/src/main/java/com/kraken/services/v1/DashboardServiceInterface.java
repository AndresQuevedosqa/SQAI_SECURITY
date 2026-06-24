package com.kraken.services.v1;

import java.util.List;
import com.kraken.dto.responses.v1.DashboardStatsResponseDTO;
import com.kraken.dto.responses.v1.HistoricalStatsDTO;
import com.kraken.dto.responses.v1.HourlyExecutionStatsDTO;
import com.kraken.dto.responses.v1.PlatformStatsDTO;

public interface DashboardServiceInterface {
    DashboardStatsResponseDTO getTestCasesStatistics();

    List<HourlyExecutionStatsDTO> getHourlyExecutionStats();

    List<HistoricalStatsDTO> getHistoricalStats(int monthsBack);

    List<PlatformStatsDTO> getPlatformStats(int year, Integer month);
}