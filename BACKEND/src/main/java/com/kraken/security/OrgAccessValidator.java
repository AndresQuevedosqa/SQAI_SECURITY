package com.kraken.security;

import com.kraken.repositories.OrganizationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class OrgAccessValidator {
    private final OrganizationRepository organizationRepository;
    private final Logger auditLog = LoggerFactory.getLogger("AUDIT");

    public OrgAccessValidator(OrganizationRepository organizationRepository) {
        this.organizationRepository = organizationRepository;
    }

    public void validate(JwtAccessContext jwt, String requestedOrgId) {
        String jwtOrgId = jwt.getOrganizationId();
        boolean isSuperAdmin = jwt.hasRole("SUPERADMIN") && jwt.isCrossOrgAccess();

        if (isSuperAdmin) {
            var orgOpt = organizationRepository.findByIdAndDeletedAtIsNull(requestedOrgId);
            if (orgOpt.isEmpty() || orgOpt.get().getActive() == null || orgOpt.get().getActive() != 1) {
                throw new OrgNotFoundException(requestedOrgId);
            }
            auditLog.info("SuperAdmin {} operating on org {}", jwt.getUserId(), requestedOrgId);
            return;
        }

        if (!jwtOrgId.equals(requestedOrgId)) {
            throw new OrgAccessDeniedException(requestedOrgId);
        }
    }
}
