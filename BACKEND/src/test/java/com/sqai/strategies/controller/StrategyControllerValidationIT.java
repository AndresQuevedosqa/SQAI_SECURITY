
package com.sqai.strategies.controller;

import com.kraken.models.Organization;
import com.kraken.models.User;
import com.kraken.models.UserOrganization;
import com.kraken.utilities.SecurityUtils;
import com.sqai.strategies.service.N8nClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import com.kraken.KrakenHydraApplication;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest(classes = KrakenHydraApplication.class)
@ActiveProfiles("test")
@AutoConfigureMockMvc
class StrategyControllerValidationIT {
    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private N8nClient n8nClient;

        @MockBean
        private SecurityUtils securityUtils;

        @BeforeEach
        void setUpSecurityContext() {
        when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(buildAuthenticatedUser());
        }

        private User buildAuthenticatedUser() {
        Organization organization = Organization.builder()
            .id("org-test-default-001")
            .name("SQA Test Org")
            .slug("sqa-test-org")
            .active(1)
            .build();

        User user = User.builder()
            .id("a0eebc99-9c0b-4ef8-bb6d-6bb9bd380b12")
            .username("admin")
            .email("superadmin@sqasa.co")
            .password("test-password")
            .active(true)
            .accountVerified(true)
            .build();

        UserOrganization userOrganization = UserOrganization.builder()
            .user(user)
            .organization(organization)
            .isDefault(true)
            .build();

        user.setOrganizations(Set.of(userOrganization));
        return user;
        }

    /**
     * Unit Test: Input length validation
     * Uses @WithMockUser for Spring Security authentication
     * Username must match DB user created in schema-test.sql (qa-tester)
     */

    @Test
    @WithMockUser(username = "superadmin@sqasa.co")
    void testInputLengthValidation() throws Exception {
        var result = mockMvc.perform(multipart("/api/v1/strategies")
            .param("inputText", "Muy corto")
            .contentType(MediaType.MULTIPART_FORM_DATA));
        result.andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].message").value("El input tiene 9 caracteres, mínimo requerido: 150"));
    }

    /**
     * Unit Test: PII detection validation
     * Uses @WithMockUser for Spring Security authentication
     * Expects HTTP 400 when email address is detected in input
     */

    @Test
    @WithMockUser(username = "superadmin@sqasa.co")
    void testPiiDetectionValidation() throws Exception {
        String piiInput = "Mi email es test@example.com y necesito más contenido para superar los 150 caracteres " +
                         "obligatorios. Lorem ipsum dolor sit amet, consectetur adipiscing elit. Sed do eiusmod tempor.";

        var result = mockMvc.perform(multipart("/api/v1/strategies")
            .param("inputText", piiInput)
            .contentType(MediaType.MULTIPART_FORM_DATA));
        result.andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.errors[0].message").value("El input contiene datos sensibles detectados: email"));
    }

    /**
     * Unit Test: Unauthenticated request
     * Expects HTTP 403 when no authentication is provided
     */

    @Test
    void testUnauthenticatedRequest() throws Exception {
        var result = mockMvc.perform(multipart("/api/v1/strategies")
            .param("inputText", "Lorem ipsum dolor sit amet, consectetur adipiscing elit. Sed do eiusmod tempor incididunt ut labore et dolore magna aliqua. Ut enim ad minim veniam, quis nostrud exercitation ullamco laboris."));
        result.andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "superadmin@sqasa.co")
    void testValidRequestReturnsAcceptedJob() throws Exception {
        when(n8nClient.generateStrategy(any())).thenReturn("{\"scope\":[]}");

        MockMultipartFile emptyFile = new MockMultipartFile(
            "inputFile",
            "",
            MediaType.TEXT_PLAIN_VALUE,
            new byte[0]
        );

        mockMvc.perform(multipart("/api/v1/strategies")
            .file(emptyFile)
                .param("inputText", "Lorem ipsum dolor sit amet, consectetur adipiscing elit. Sed do eiusmod tempor incididunt ut labore et dolore magna aliqua. Ut enim ad minim veniam, quis nostrud exercitation ullamco laboris.")
                .param("systemType", "web")
                .param("stack", "react")
                .param("nfrs", "performance")
                .param("constraints", "no-external-apis")
                .contentType(MediaType.MULTIPART_FORM_DATA))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.jobId").isNotEmpty())
            .andExpect(jsonPath("$.status").value("QUEUED"));
    }
}
