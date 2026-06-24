package com.sqai.strategies.controller;

import com.sqai.strategies.repository.RiskAuditLogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
class RiskAuditLogControllerIT {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private RiskAuditLogRepository repository;

    @Test
    void getAll_returnsOk() throws Exception {
        mockMvc.perform(get("/api/v1/risk-audit-log"))
                .andExpect(status().isOk());
    }
}
