package com.kraken.services.v1;

import com.kraken.dto.requests.v1.CreateIntegrationConnectionRequestDTO;
import com.kraken.dto.requests.v1.UpdateIntegrationConnectionRequestDTO;
import com.kraken.dto.responses.v1.ConnectionActiveResponseDTO;
import com.kraken.dto.responses.v1.ConnectionDestinationResponseDTO;
import com.kraken.dto.responses.v1.ConnectionTestResult;
import com.kraken.dto.responses.v1.IntegrationConnectionResponseDTO;

import java.util.List;

public interface ConnectionServiceInterface {

    IntegrationConnectionResponseDTO createConnection(CreateIntegrationConnectionRequestDTO request);

    IntegrationConnectionResponseDTO updateConnection(String id, UpdateIntegrationConnectionRequestDTO request);

    IntegrationConnectionResponseDTO updateStatus(String id, String status);

    ConnectionTestResult testConnection(String id);

    List<IntegrationConnectionResponseDTO> listConnections(String provider, String environment, String status);

    List<ConnectionActiveResponseDTO> getActiveConnections();

    List<ConnectionDestinationResponseDTO> getConnectionDestinations(String id, String stateFilter);
}
