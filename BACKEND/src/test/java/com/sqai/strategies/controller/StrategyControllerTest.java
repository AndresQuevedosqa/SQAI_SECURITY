package com.sqai.strategies.controller;

import com.sqai.strategies.dto.StrategyGenerationRequest;
import com.sqai.strategies.dto.StrategyJobResponse;
import com.sqai.strategies.service.StrategyServiceMock;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import java.security.Principal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles("mock")
class StrategyControllerTest {
    private final StrategyServiceMock strategyService = new StrategyServiceMock();
    private final StrategyController controller = new StrategyController(strategyService, null);

    private final Principal principal = () -> "mock-user";

    @Test
    void generateStrategy_returnsAcceptedJob() {
        StrategyGenerationRequest req = new StrategyGenerationRequest();
        req.setInputText("test input");

        var response = controller.generateStrategy(req, principal);

        assertEquals(HttpStatus.ACCEPTED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("mock-job-1", response.getBody().getJobId());
        assertEquals("QUEUED", response.getBody().getStatus());
    }

    @Test
    void getGenerationJob_returnsCurrentJobState() {
        var response = controller.getGenerationJob("mock-job-1", principal);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        StrategyJobResponse body = (StrategyJobResponse) response.getBody();
        assertEquals("mock-job-1", body.getJobId());
        assertEquals("COMPLETED", body.getStatus());
        assertEquals(1L, body.getStrategyId());
    }

    @Test
    void getVersions_returnsVersionList() {
        var response = controller.getVersions(1L, false, principal);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
    }

    @Test
    void getVersion_returnsRequestedVersion() {
        var response = controller.getVersion(1L, 1, principal);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        var body = (com.sqai.strategies.dto.StrategyVersionResponse) response.getBody();
        assertEquals(1, body.getVersion());
    }
}
