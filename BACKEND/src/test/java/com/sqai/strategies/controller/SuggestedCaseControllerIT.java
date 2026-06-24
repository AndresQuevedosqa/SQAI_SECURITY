package com.sqai.strategies.controller;

import com.sqai.strategies.repository.SuggestedCaseRepository;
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
class SuggestedCaseControllerIT {
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private SuggestedCaseRepository repository;

    @Test
    void getAll_returnsOk() throws Exception {
        mockMvc.perform(get("/api/v1/suggested-case"))
                .andExpect(status().isOk());
    }
}
