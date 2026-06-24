package com.sqai.strategies.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sqai.strategies.dto.StrategyVersionResponse;
import com.sqai.strategies.entity.Strategy;
import com.sqai.strategies.entity.StrategyVersion;
import com.sqai.strategies.repository.StrategyVersionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StrategyVersionService {
    private final StrategyVersionRepository strategyVersionRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    public void saveVersionSnapshot(Strategy strategy) {
        if (strategy == null || strategy.getId() == null || strategy.getVersion() == null) {
            return;
        }

        boolean alreadyExists = strategyVersionRepository
            .findByStrategyIdAndVersion(strategy.getId(), strategy.getVersion())
            .isPresent();
        if (alreadyExists) {
            return;
        }

        StrategyVersion version = new StrategyVersion();
        version.setStrategyId(strategy.getId());
        version.setVersion(strategy.getVersion());
        version.setStatus(strategy.getStatus());
        version.setCreatedBy(strategy.getCreatedBy());
        version.setOrgId(strategy.getOrgId());
        version.setInputText(strategy.getInputText());
        version.setSystemType(strategy.getSystemType());
        version.setStack(strategy.getStack());
        version.setNfrs(strategy.getNfrs());
        version.setConstraints(strategy.getConstraints());
        version.setOutput(strategy.getOutput());
        version.setCreatedAt(strategy.getCreatedAt());
        version.setUpdatedAt(strategy.getUpdatedAt());
        version.setReviewedAt(strategy.getReviewedAt());
        version.setReviewedBy(strategy.getReviewedBy());
        version.setRejectionComment(strategy.getRejectionComment());
        version.setArchived(Boolean.FALSE);

        strategyVersionRepository.save(version);
    }

    @Transactional(readOnly = true)
    public List<StrategyVersionResponse> getVersions(Long strategyId, String orgId, boolean includeArchived) {
        List<StrategyVersion> versions = includeArchived
            ? strategyVersionRepository.findByStrategyIdAndOrgIdOrderByVersionDesc(strategyId, orgId)
            : strategyVersionRepository.findByStrategyIdAndOrgIdAndArchivedFalseOrderByVersionDesc(strategyId, orgId);

        List<StrategyVersionResponse> result = new ArrayList<>();
        for (StrategyVersion version : versions) {
            result.add(toResponse(version));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public StrategyVersionResponse getVersion(Long strategyId, Integer version, String orgId) {
        return strategyVersionRepository.findByStrategyIdAndVersionAndOrgId(strategyId, version, orgId)
            .map(this::toResponse)
            .orElse(null);
    }

    @Transactional
    public boolean deleteVersion(Long strategyId, Integer version, String orgId) {
        return strategyVersionRepository.findByStrategyIdAndVersionAndOrgId(strategyId, version, orgId)
            .map(entity -> {
                strategyVersionRepository.delete(entity);
                return true;
            })
            .orElse(false);
    }

    private StrategyVersionResponse toResponse(StrategyVersion entity) {
        StrategyVersionResponse response = new StrategyVersionResponse();
        response.setStrategyId(entity.getStrategyId());
        response.setVersion(entity.getVersion());
        response.setStatus(entity.getStatus());
        response.setCreatedBy(entity.getCreatedBy());
        response.setOrgId(entity.getOrgId());
        response.setInputText(entity.getInputText());
        response.setSystemType(entity.getSystemType());
        response.setStack(entity.getStack());
        try {
            response.setNfrs(objectMapper.readValue(entity.getNfrs(), String[].class));
            response.setConstraints(objectMapper.readValue(entity.getConstraints(), String[].class));
        } catch (Exception e) {
            response.setNfrs(new String[0]);
            response.setConstraints(new String[0]);
        }
        response.setOutput(entity.getOutput());
        response.setCreatedAt(entity.getCreatedAt());
        response.setUpdatedAt(entity.getUpdatedAt());
        response.setReviewedAt(entity.getReviewedAt());
        response.setReviewedBy(entity.getReviewedBy());
        response.setRejectionComment(entity.getRejectionComment());
        response.setArchived(entity.getArchived());
        return response;
    }
}
