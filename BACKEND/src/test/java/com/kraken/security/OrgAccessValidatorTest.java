package com.kraken.security;

import com.kraken.repositories.OrganizationRepository;
import com.kraken.security.JwtAccessContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.Optional;
import com.kraken.models.Organization;

class OrgAccessValidatorTest {
    private OrganizationRepository orgRepo;
    private OrgAccessValidator validator;
    private JwtAccessContext jwt;

    @BeforeEach
    void setUp() {
        orgRepo = mock(OrganizationRepository.class);
        validator = new OrgAccessValidator(orgRepo);
        jwt = mock(JwtAccessContext.class);
    }

    @Test
    void superAdmin_crossOrgAccess_orgExists_passes() {
        when(jwt.hasRole("SUPERADMIN")).thenReturn(true);
        when(jwt.isCrossOrgAccess()).thenReturn(true);
        Organization org = new Organization();
        org.setId("ORG-2");
        org.setActive(1);
        when(orgRepo.findByIdAndDeletedAtIsNull("ORG-2")).thenReturn(Optional.of(org));
        when(jwt.getUserId()).thenReturn("admin");
        validator.validate(jwt, "ORG-2");
        // No exception expected
    }

    @Test
    void superAdmin_crossOrgAccess_orgNotExists_throws() {
        when(jwt.hasRole("SUPERADMIN")).thenReturn(true);
        when(jwt.isCrossOrgAccess()).thenReturn(true);
        when(orgRepo.findByIdAndDeletedAtIsNull("ORG-2")).thenReturn(Optional.empty());
        assertThrows(OrgNotFoundException.class, () -> validator.validate(jwt, "ORG-2"));
    }

    @Test
    void standardUser_matchingOrg_passes() {
        when(jwt.hasRole("SUPERADMIN")).thenReturn(false);
        when(jwt.getOrganizationId()).thenReturn("ORG-1");
        validator.validate(jwt, "ORG-1");
        // No exception expected
    }

    @Test
    void standardUser_differentOrg_throws() {
        when(jwt.hasRole("SUPERADMIN")).thenReturn(false);
        when(jwt.getOrganizationId()).thenReturn("ORG-1");
        assertThrows(OrgAccessDeniedException.class, () -> validator.validate(jwt, "ORG-2"));
    }

    @Test
    void superAdmin_withoutCrossOrgAccess_behavesAsStandard() {
        when(jwt.hasRole("SUPERADMIN")).thenReturn(true);
        when(jwt.isCrossOrgAccess()).thenReturn(false);
        when(jwt.getOrganizationId()).thenReturn("ORG-1");
        assertThrows(OrgAccessDeniedException.class, () -> validator.validate(jwt, "ORG-2"));
    }
}
