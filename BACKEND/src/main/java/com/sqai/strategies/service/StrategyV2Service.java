package com.sqai.strategies.service;

import com.sqai.strategies.dto.StrategyV2Request;
import com.sqai.strategies.dto.StrategyV2Response;
import com.sqai.strategies.entity.StrategyV2;
import com.sqai.strategies.repository.StrategyV2Repository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.security.Principal;
import java.time.LocalDateTime;

@Service
public class StrategyV2Service {
    @Autowired
    private StrategyV2Repository strategyV2Repository;

    public StrategyV2Response createStrategyV2(StrategyV2Request request, Principal principal) {
        StrategyV2 entity = new StrategyV2();
        entity.setProjectName(request.getProjectName());
        entity.setMetodologia(request.getMetodologia());
        entity.setSprintDuracion(request.getSprintDuracion());
        entity.setDocumentoMarkdown(request.getDocumentoMarkdown());
        entity.setRiesgos(request.getRiesgos());
        entity.setFechaCreacion(LocalDateTime.now());
        StrategyV2 saved = strategyV2Repository.save(entity);
        return toResponse(saved);
    }

    public StrategyV2Response getStrategyV2(Long id) {
        return strategyV2Repository.findById(id).map(this::toResponse).orElse(null);
    }

    private StrategyV2Response toResponse(StrategyV2 entity) {
        StrategyV2Response dto = new StrategyV2Response();
        dto.setId(entity.getId());
        dto.setProjectName(entity.getProjectName());
        dto.setMetodologia(entity.getMetodologia());
        dto.setSprintDuracion(entity.getSprintDuracion());
        dto.setFechaCreacion(entity.getFechaCreacion());
        dto.setDocumentoMarkdown(entity.getDocumentoMarkdown());
        dto.setRiesgos(entity.getRiesgos());
        return dto;
    }
}
