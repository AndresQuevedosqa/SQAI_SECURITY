package com.kraken.services.v1;

import com.kraken.dto.requests.v1.RefinementApproveRequestDTO;
import com.kraken.dto.requests.v1.RefinementExportRequestDTO;
import com.kraken.dto.responses.v1.RefinementApprovedCaseResponseDTO;
import com.kraken.dto.responses.v1.RefinementExportDocumentDTO;
import com.kraken.dto.requests.v1.UserStoryInvestRequestDTO;
import com.kraken.dto.responses.v1.UserStoryInvestResponseDTO;

import java.util.List;

public interface UserStoryInvestServiceInterface {
    UserStoryInvestResponseDTO validateInvest(UserStoryInvestRequestDTO request);

    RefinementApprovedCaseResponseDTO approveRefinementCase(RefinementApproveRequestDTO request, String userId, String orgId);

    RefinementExportDocumentDTO exportApprovedRefinementCases(RefinementExportRequestDTO request, String userId, String orgId);

    List<RefinementApprovedCaseResponseDTO> getRefinementHistory(String orgId, int limit);
}
