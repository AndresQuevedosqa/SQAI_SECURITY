package com.kraken.repositories;

import com.kraken.models.RefinementApprovedCase;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RefinementApprovedCaseRepository extends JpaRepository<RefinementApprovedCase, Long> {

    List<RefinementApprovedCase> findByIdInAndOrganizationId(List<Long> ids, String organizationId);

    Page<RefinementApprovedCase> findByOrganizationIdOrderByApprovedAtDesc(String organizationId, Pageable pageable);
}
