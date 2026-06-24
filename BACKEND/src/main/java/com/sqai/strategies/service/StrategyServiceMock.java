package com.sqai.strategies.service;

import com.sqai.strategies.dto.StrategyGenerationRequest;
import com.sqai.strategies.dto.StrategyJobResponse;
import com.sqai.strategies.dto.StrategyResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import java.security.Principal;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import com.sqai.strategies.dto.StrategyVersionResponse;

@Service
@Profile("mock")
public class StrategyServiceMock extends StrategyService {
    public StrategyJobResponse createGenerationJob(StrategyGenerationRequest request, Principal principal) {
        StrategyJobResponse response = new StrategyJobResponse();
        response.setJobId("mock-job-1");
        response.setStatus("QUEUED");
        response.setProgressPct(0);
        response.setCurrentStage("QUEUED");
        return response;
    }

    public StrategyJobResponse getGenerationJob(String jobId, Principal principal) {
        StrategyJobResponse response = new StrategyJobResponse();
        response.setJobId(jobId);
        response.setStatus("COMPLETED");
        response.setProgressPct(100);
        response.setCurrentStage("COMPLETED");
        response.setStrategyId(1L);
        return response;
    }

    public List<StrategyVersionResponse> getVersions(Long id, boolean includeArchived, Principal principal) {
        List<StrategyVersionResponse> versions = new ArrayList<>();
        StrategyVersionResponse v1 = new StrategyVersionResponse();
        v1.setStrategyId(id);
        v1.setVersion(1);
        v1.setStatus("GENERATED");
        v1.setArchived(Boolean.FALSE);
        versions.add(v1);
        return versions;
    }

    public StrategyVersionResponse getVersion(Long id, Integer version, Principal principal) {
        StrategyVersionResponse response = new StrategyVersionResponse();
        response.setStrategyId(id);
        response.setVersion(version);
        response.setStatus("GENERATED");
        response.setArchived(Boolean.FALSE);
        return response;
    }

    @Override
    public StrategyResponse generateStrategy(StrategyGenerationRequest request, Principal principal) {
        StrategyResponse resp = new StrategyResponse();
        resp.setId(1L);
        resp.setStatus("GENERATED");
        resp.setVersion(1);
        resp.setCreatedBy(principal != null ? principal.getName() : "mock-user");
        resp.setOrgId("mock-org");
        resp.setInputText(request.getInputText());
        resp.setSystemType(request.getSystemType());
        resp.setStack(request.getStack());
        resp.setNfrs(request.getNfrs());
        resp.setConstraints(request.getConstraints());
        resp.setOutput("Estrategia generada mock");
        resp.setCreatedAt(new Date());
        resp.setUpdatedAt(new Date());
        return resp;
    }
}
