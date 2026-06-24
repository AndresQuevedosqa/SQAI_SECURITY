package com.kraken.services.v1;

import com.kraken.dto.requests.v1.ExportTestCasesRequestDTO;
import com.kraken.dto.responses.v1.ValidationResult;
import com.kraken.enums.Permission;
import com.kraken.exceptions.IllegalOperationException;
import com.kraken.models.IntegrationConnection;
import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.repositories.IntegrationConnectionRepository;
import com.kraken.utilities.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ExportValidationService {

    private final AclService aclService;
    private final SecurityUtils securityUtils;
    private final IntegrationConnectionRepository integrationConnectionRepository;

    @Transactional(readOnly = true)
    public ValidationResult validate(ExportTestCasesRequestDTO request) {
        if (!aclService.hasPermission(Permission.EXTERNAL_INTEGRATIONS_INDEX)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Missing permission EXTERNAL_INTEGRATIONS_INDEX");
        }
        if (!aclService.hasPermission(Permission.TEST_CASE_GENERATOR_PROCESS)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Missing permission TEST_CASE_GENERATOR_PROCESS");
        }

        // getCases() now normalizes both 'cases' and 'test_case_ids' formats automatically
        List<ExportTestCasesRequestDTO.ExportCasePayloadDTO> cases = request.getCases();
        int batchSize = cases != null ? cases.size() : 0;
        
        if (batchSize < 1 || batchSize > 100) {
            throw new IllegalOperationException("Batch size must be between 1 and 100 test cases");
        }

        String organizationId = getCurrentOrganizationId();
        IntegrationConnection connection = integrationConnectionRepository
            .findByIdAndOrganizationId(request.getConnectionId(), organizationId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection not found for organization"));

        if (!"enabled".equalsIgnoreCase(connection.getStatus())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Connection is disabled");
        }

        return ValidationResult.ok(organizationId, connection.getId(), batchSize);
    }

    private String getCurrentOrganizationId() {
        User user = securityUtils.getCurrentAuthenticatedUser();
        Organization org = user.getDefaultOrganization();
        if (org == null || org.getId() == null || org.getId().isBlank()) {
            throw new IllegalOperationException("Authenticated user has no default organization");
        }
        return org.getId();
    }
}
