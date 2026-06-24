package com.kraken.security;

import com.kraken.repositories.OrganizationRepository;
import org.springframework.stereotype.Component;

@Component
public class OrgAccessValidatorFactory {
    private final OrganizationRepository organizationRepository;

    public OrgAccessValidatorFactory(OrganizationRepository organizationRepository) {
        this.organizationRepository = organizationRepository;
    }

    public OrgAccessValidator create() {
        return new OrgAccessValidator(organizationRepository);
    }
}
