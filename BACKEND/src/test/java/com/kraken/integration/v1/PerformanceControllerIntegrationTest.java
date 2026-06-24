package com.kraken.integration.v1;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kraken.controllers.v1.PerformanceController;
import com.performance.scriptsPerformance.dto.CreateScriptDto;
import com.performance.scriptsPerformance.dto.CreateCollectionDto;
import com.performance.scriptsPerformance.dto.CollectionExecutionResultDto;
import com.performance.scriptsPerformance.dto.CreateSecretDto;
import com.performance.scriptsPerformance.dto.ImportResultDto;
import com.performance.scriptsPerformance.dto.InitiateExecutionDto;
import com.performance.scriptsPerformance.dto.PerformanceExecutionDto;
import com.performance.scriptsPerformance.dto.PerformanceCollectionDto;
import com.performance.scriptsPerformance.dto.PerformanceParentScriptModelDto;
import com.performance.scriptsPerformance.dto.PerformanceParentScriptViewDto;
import com.performance.scriptsPerformance.dto.PerformanceScriptDto;
import com.performance.scriptsPerformance.dto.PerformanceSecretDto;
import com.performance.scriptsPerformance.dto.ImportedStepDto;
import com.performance.scriptsPerformance.dto.UpdateScriptDto;
import com.performance.scriptsPerformance.enums.ExecutionStatus;
import com.performance.scriptsPerformance.exception.ExecutionNotFoundException;
import com.performance.scriptsPerformance.exception.SecretReferenceException;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepAuthRepository;
import com.performance.scriptsPerformance.repository.PerformanceScriptStepRepository;
import com.performance.scriptsPerformance.service.PerformanceCollectionService;
import com.performance.scriptsPerformance.service.PerformanceExecutionService;
import com.performance.scriptsPerformance.service.PerformanceImportService;
import com.performance.scriptsPerformance.service.PerformanceJmeterExportService;
import com.performance.scriptsPerformance.service.PerformanceResultsService;
import com.performance.scriptsPerformance.service.PerformanceSavedScriptService;
import com.performance.scriptsPerformance.service.PerformanceScriptCaseService;
import com.performance.scriptsPerformance.service.PerformanceScriptService;
import com.performance.scriptsPerformance.service.PerformanceScriptVariableService;
import com.performance.scriptsPerformance.service.PerformanceSecretService;
import com.performance.scriptsPerformance.service.PerformanceTemplateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.data.web.PageableHandlerMethodArgumentResolver;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PerformanceControllerIntegrationTest {

    private MockMvc mockMvc;
    private ObjectMapper objectMapper;

    @Mock
    private PerformanceScriptService scriptService;
    @Mock
    private PerformanceImportService importService;
    @Mock
    private PerformanceTemplateService templateService;
    @Mock
    private PerformanceSecretService secretService;
    @Mock
    private PerformanceExecutionService executionService;
    @Mock
    private PerformanceCollectionService collectionService;
    @Mock
    private PerformanceScriptCaseService caseService;
    @Mock
    private PerformanceResultsService resultsService;
    @Mock
    private PerformanceSavedScriptService savedScriptService;
    @Mock
    private PerformanceScriptVariableService scriptVariableService;
    @Mock
    private PerformanceJmeterExportService jmeterExportService;
    @Mock
    private PerformanceScriptStepRepository stepRepository;
    @Mock
    private PerformanceScriptStepAuthRepository stepAuthRepository;
    @Mock
    private com.kraken.utilities.SecurityUtils securityUtils;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        com.kraken.models.Organization organization = com.kraken.models.Organization.builder()
            .id("org-1")
            .name("Org Demo")
            .slug("org-demo")
            .build();
        com.kraken.models.User user = com.kraken.models.User.builder()
            .id("user-1")
            .username("tester")
            .email("tester@example.com")
            .password("secret")
            .organizations(Set.of(com.kraken.models.UserOrganization.builder()
                .organization(organization)
                .isDefault(true)
                .build()))
            .build();
        lenient().when(securityUtils.getCurrentAuthenticatedUser()).thenReturn(user);

        PerformanceController controller = new PerformanceController(
            scriptService,
            importService,
            templateService,
            secretService,
            executionService,
            collectionService,
            caseService,
            resultsService,
            savedScriptService,
            scriptVariableService,
            jmeterExportService,
            stepRepository,
            stepAuthRepository,
            securityUtils
        );

        mockMvc = MockMvcBuilders.standaloneSetup(controller)
            .setCustomArgumentResolvers(new PageableHandlerMethodArgumentResolver())
            .setMessageConverters(new MappingJackson2HttpMessageConverter(objectMapper))
            .build();
    }

    @Test
    void should_createScript_whenPostScripts_thenStatus201() throws Exception {
        PerformanceScriptDto created = PerformanceScriptDto.builder().id("script-1").name("Smoke Script").build();
        when(scriptService.createScript(any(CreateScriptDto.class), anyString(), anyString())).thenReturn(created);

        mockMvc.perform(post("/api/v1/performance/scripts")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(CreateScriptDto.builder().name("Smoke Script").build())))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value("script-1"));
    }

    @Test
    void should_listScripts_whenGetScripts_thenStatus200() throws Exception {
        PerformanceScriptDto dto = PerformanceScriptDto.builder().id("script-1").name("Listable Script").build();
        when(scriptService.listScriptsByOrganization(anyString(), any(), any())).thenReturn(
            new PageImpl<>(List.of(dto), PageRequest.of(0, 20), 1)
        );

        mockMvc.perform(get("/api/v1/performance/scripts")
                .param("page", "0")
                .param("size", "20"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value("script-1"));
    }

    @Test
    void should_getParentScriptView_whenGetParentView_thenStatus200() throws Exception {
        PerformanceParentScriptViewDto dto = PerformanceParentScriptViewDto.builder()
            .id("script-1")
            .name("PRUEBA3")
            .origin("manual")
            .scriptType("api")
            .scriptModel(PerformanceParentScriptModelDto.builder()
                .requests(List.of())
                .variables(List.of())
                .dataFiles(List.of())
                .protocol("http")
                .build())
            .build();

        when(scriptService.getParentScriptView("script-1", "org-1")).thenReturn(dto);

        mockMvc.perform(get("/api/v1/performance/scripts/{id}/parent-view", "script-1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value("script-1"))
            .andExpect(jsonPath("$.script_model.protocol").value("http"))
            .andExpect(jsonPath("$.origin").value("manual"));
    }

    @Test
    void should_importScriptFromMultipartFile_whenPostScriptsImport_thenStatus200() throws Exception {
        PerformanceScriptDto created = PerformanceScriptDto.builder().id("script-1").name("Imported Script").build();
        when(importService.importToNewScriptFromUploadedFile(any(), any(), anyString(), anyString())).thenReturn(created);

        MockMultipartFile file = new MockMultipartFile(
            "file",
            "demo.postman_collection.json",
            MediaType.APPLICATION_JSON_VALUE,
            "{\"info\":{},\"item\":[]}".getBytes()
        );

        mockMvc.perform(multipart("/api/v1/performance/scripts/import")
                .file(file)
                .param("format", "POSTMAN"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value("script-1"));
    }

    @Test
    void should_importAndAttachScriptFromMultipartFile_whenPostImportAndAttach_thenStatus200() throws Exception {
        PerformanceScriptDto script = PerformanceScriptDto.builder().id("script-1").name("Imported Script").build();
        when(importService.importAndAttachToScriptFromUploadedFile(anyString(), any(), any(), anyString(), anyString())).thenReturn(script);

        MockMultipartFile file = new MockMultipartFile(
            "file",
            "demo.postman_collection.json",
            MediaType.APPLICATION_JSON_VALUE,
            "{\"info\":{},\"item\":[]}".getBytes()
        );

        mockMvc.perform(multipart("/api/v1/performance/scripts/import")
                .file(file)
            .param("scriptId", "script-1")
                .param("format", "POSTMAN"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value("script-1"));
    }

            @Test
            void should_createCollection_whenPostCollections_thenStatus201() throws Exception {
            PerformanceCollectionDto created = PerformanceCollectionDto.builder().id("collection-1").name("Proyecto Login").build();
            when(collectionService.createCollection(any(CreateCollectionDto.class), anyString(), anyString())).thenReturn(created);

            mockMvc.perform(post("/api/v1/performance/collections")
                .param("organizationId", "org-1")
                .param("currentUserId", "user-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(CreateCollectionDto.builder().name("Proyecto Login").build())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("collection-1"));
            }

    @Test
    void should_editScript_whenPutScript_thenStatus200() throws Exception {
        PerformanceScriptDto edited = PerformanceScriptDto.builder().id("script-1").name("Edited Script").build();
        when(scriptService.editScript(anyString(), any(UpdateScriptDto.class), anyString(), anyString())).thenReturn(edited);

        mockMvc.perform(put("/api/v1/performance/scripts/{id}", "script-1")
                .param("organizationId", "org-1")
                .param("currentUserId", "user-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(UpdateScriptDto.builder().name("Edited Script").build())))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Edited Script"));
    }

    @Test
    void should_listSecrets_whenGetSecrets_thenStatus200() throws Exception {
        PerformanceSecretDto secret = PerformanceSecretDto.builder().id("secret-1").alias("api-key").build();
        when(secretService.getSecretsList(anyString(), any())).thenReturn(
            new PageImpl<>(List.of(secret), PageRequest.of(0, 10), 1)
        );

        mockMvc.perform(get("/api/v1/performance/secrets")
                .param("organizationId", "org-1")
                .param("page", "0")
                .param("size", "10"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content[0].id").value("secret-1"));
    }

    @Test
    void should_return403_whenPostSecretAndUserIsNotLeader() throws Exception {
        mockMvc.perform(post("/api/v1/performance/secrets")
                .param("organizationId", "org-1")
                .param("currentUserId", "user-1")
                .param("isLeader", "false")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(CreateSecretDto.builder().alias("api-key").build())))
            .andExpect(status().isForbidden());
    }

    @Test
    void should_createSecret_whenPostSecretAsLeader_thenStatus201() throws Exception {
        PerformanceSecretDto created = PerformanceSecretDto.builder().id("secret-1").alias("api-key").build();
        when(secretService.createSecret(any(CreateSecretDto.class), anyString(), anyString())).thenReturn(created);

        mockMvc.perform(post("/api/v1/performance/secrets")
                .param("organizationId", "org-1")
                .param("currentUserId", "user-1")
                .param("isLeader", "true")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(CreateSecretDto.builder().alias("api-key").build())))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.id").value("secret-1"));
    }

    @Test
    void should_return409_whenDeleteSecretAndStillReferenced() throws Exception {
        doThrow(new SecretReferenceException("secret-1", "referenciado por script"))
            .when(secretService).deleteSecret("secret-1", "org-1", "user-1");

        mockMvc.perform(delete("/api/v1/performance/secrets/{id}", "secret-1")
                .param("organizationId", "org-1")
                .param("currentUserId", "user-1")
                .param("isLeader", "true"))
            .andExpect(status().isConflict());
    }

    @Test
    void should_initiateExecution_whenPostExecute_thenStatus201() throws Exception {
        com.performance.scriptsPerformance.dto.ScriptExecutionSyncResponseDto execution = com.performance.scriptsPerformance.dto.ScriptExecutionSyncResponseDto.builder()
            .executionId("exec-1")
            .scriptId("script-1")
            .statusCode(200)
            .success(true)
            .build();

        when(executionService.executeScriptAndWait(any(InitiateExecutionDto.class), anyString(), anyString())).thenReturn(execution);

        mockMvc.perform(post("/api/v1/performance/scripts/{id}/execute", "script-1")
                .param("organizationId", "org-1")
                .param("currentUserId", "user-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(InitiateExecutionDto.builder().environmentId("env-1").build())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.executionId").value("exec-1"));
    }

    @Test
    void should_getExecutionResults_whenGetResults_thenStatus200() throws Exception {
        List<com.performance.scriptsPerformance.dto.ScriptExecutionHistoryDto.ExecutionResultDetailDto> details = List.of(
            com.performance.scriptsPerformance.dto.ScriptExecutionHistoryDto.ExecutionResultDetailDto.builder()
                .executionId("exec-1")
                .stepOrder(1)
                .statusCode(200)
                .statusResponse("OK")
                .build()
        );

        when(executionService.getExecutionResultDetails("exec-1", "org-1")).thenReturn(details);

        mockMvc.perform(get("/api/v1/performance/executions/{executionId}/results", "exec-1")
                .param("organizationId", "org-1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status_code").value(200));
    }

    @Test
    void should_return404_whenGetExecutionResultsAndExecutionMissing() throws Exception {
        when(executionService.getExecutionResultDetails("missing", "org-1"))
            .thenThrow(new ExecutionNotFoundException("missing"));

        mockMvc.perform(get("/api/v1/performance/executions/{executionId}/results", "missing")
                .param("organizationId", "org-1"))
            .andExpect(status().isNotFound());
    }

    @Test
    void should_return400_whenPatchStatusActionIsInvalid() throws Exception {
        mockMvc.perform(patch("/api/v1/performance/scripts/{id}/status", "script-1")
                .param("organizationId", "org-1")
                .param("currentUserId", "user-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"unsupported\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void should_setScriptIdFromPath_whenInitiateExecutionCalled() throws Exception {
        com.performance.scriptsPerformance.dto.ScriptExecutionSyncResponseDto execution = com.performance.scriptsPerformance.dto.ScriptExecutionSyncResponseDto.builder()
            .executionId("exec-2")
            .scriptId("script-path-id")
            .statusCode(200)
            .success(true)
            .build();

        when(executionService.executeScriptAndWait(any(InitiateExecutionDto.class), anyString(), anyString())).thenReturn(execution);

        mockMvc.perform(post("/api/v1/performance/scripts/{id}/execute", "script-path-id")
                .param("organizationId", "org-1")
                .param("currentUserId", "user-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
            .andExpect(status().isOk());

        verify(executionService).executeScriptAndWait(any(InitiateExecutionDto.class), anyString(), anyString());
    }

    @Test
    void should_executeCollection_whenPostCollectionExecute_thenStatus201() throws Exception {
        CollectionExecutionResultDto result = CollectionExecutionResultDto.builder()
            .totalRequested(2)
            .totalStarted(2)
            .executions(List.of(
                PerformanceExecutionDto.builder().id("exec-1").status(ExecutionStatus.EJECUTANDO).build(),
                PerformanceExecutionDto.builder().id("exec-2").status(ExecutionStatus.EJECUTANDO).build()
            ))
            .build();
        when(executionService.initiateCollectionExecution(anyString(), any(), anyString(), anyString())).thenReturn(result);

        mockMvc.perform(post("/api/v1/performance/collections/{id}/execute", "collection-1")
                .param("organizationId", "org-1")
                .param("currentUserId", "user-1")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"parallel\":true,\"executionMode\":\"LOAD\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.totalStarted").value(2));
    }
}
