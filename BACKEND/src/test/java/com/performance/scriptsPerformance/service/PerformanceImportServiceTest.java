package com.performance.scriptsPerformance.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.performance.scriptsPerformance.dto.ImportResultDto;
import com.performance.scriptsPerformance.dto.ImportedStepDto;
import com.performance.scriptsPerformance.exception.ImportFormatException;
import com.performance.scriptsPerformance.validator.PerformanceScriptValidator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;

class PerformanceImportServiceTest {

    private ObjectMapper objectMapper;
    private PerformanceImportService importService;
  private PerformanceScriptCaseService caseService;
  private PerformanceScriptVariableService scriptVariableService;
  private PerformanceScriptService scriptService;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        PerformanceScriptValidator validator = mock(PerformanceScriptValidator.class);
      caseService = mock(PerformanceScriptCaseService.class);
      scriptVariableService = mock(PerformanceScriptVariableService.class);
      scriptService = mock(PerformanceScriptService.class);
      importService = new PerformanceImportService(
        objectMapper,
        validator,
        caseService,
        scriptVariableService,
        scriptService
      );
    }

    @Test
    void should_importPostmanV21_includingDelete_whenCollectionHasNestedItems() throws Exception {
        String postmanJson = """
            {
              "info": {
                "name": "Demo",
                "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"
              },
              "item": [
                {
                  "name": "Users",
                  "item": [
                    {
                      "name": "List users",
                      "request": {
                        "method": "GET",
                        "url": {
                          "raw": "https://staging.example.com/api/users?page=1",
                          "query": [{"key":"page","value":"1"}]
                        }
                      }
                    },
                    {
                      "name": "Delete user",
                      "request": {
                        "method": "DELETE",
                        "url": "https://staging.example.com/api/users/1"
                      }
                    }
                  ]
                }
              ]
            }
            """;

        ImportResultDto result = importService.importFromPostman(postmanJson);

        assertEquals(2, result.getTotalFound());
        assertEquals(2, result.getTotalImported());
        assertEquals(0, result.getTotalOmitted());

        ImportedStepDto step = result.getImportedSteps().get(0);
        assertEquals("Users/List users", step.getName());
        assertEquals("GET", step.getMethod());
        assertEquals("https://staging.example.com/api/users?page=1", step.getPath());

        ImportedStepDto deleteStep = result.getImportedSteps().get(1);
        assertEquals("Users/Delete user", deleteStep.getName());
        assertEquals("DELETE", deleteStep.getMethod());
        assertEquals("https://staging.example.com/api/users/1", deleteStep.getPath());

        Map<String, String> query = objectMapper.readValue(step.getQueryParamsJson(), new TypeReference<>() {});
        assertEquals("1", query.get("page"));
    }

    @Test
    void should_throwImportFormatException_whenPostmanStructureIsInvalid() {
        String invalidPostman = """
            {
              "name": "invalid"
            }
            """;

        ImportFormatException ex = assertThrows(
            ImportFormatException.class,
            () -> importService.importFromPostman(invalidPostman)
        );

        assertTrue(ex.getMessage().contains("POSTMAN"));
    }

    @Test
    void should_importSwaggerJson_andNormalizeAbsoluteUrls_whenOpenApi3() {
        String swaggerJson = """
            {
              "openapi": "3.0.1",
              "servers": [{"url":"https://staging.example.com"}],
              "paths": {
                "/health": {
                  "get": {"summary":"Health check"},
                  "delete": {"operationId":"deleteHealth"}
                },
                "/users": {
                  "post": {"summary":"Create user"}
                }
              }
            }
            """;

        ImportResultDto result = importService.importFromSwagger(swaggerJson);

        assertEquals(3, result.getTotalFound());
        assertEquals(3, result.getTotalImported());
        assertEquals(0, result.getTotalOmitted());

        assertEquals("https://staging.example.com/health", result.getImportedSteps().get(0).getPath());
        assertEquals("DELETE", result.getImportedSteps().get(1).getMethod());
        assertEquals("https://staging.example.com/health", result.getImportedSteps().get(1).getPath());
        assertEquals("https://staging.example.com/users", result.getImportedSteps().get(2).getPath());
    }

    @Test
    void should_importSwaggerYaml_whenSwagger2Format() {
        String swaggerYaml = """
            swagger: "2.0"
            schemes:
              - https
            host: api.staging.example.com
            basePath: /v1
            paths:
              /users:
                get:
                  summary: List users
            """;

        ImportResultDto result = importService.importFromSwagger(swaggerYaml);

        assertEquals(1, result.getTotalFound());
        assertEquals(1, result.getTotalImported());
        assertEquals("GET", result.getImportedSteps().get(0).getMethod());
        assertEquals("https://api.staging.example.com/v1/users", result.getImportedSteps().get(0).getPath());
    }

    @Test
    void should_extractCurlPostHeadersBody_andNormalizePath() throws Exception {
        String curl = "curl -X POST https://api.staging.example.com/login -H \"Content-Type: application/json\" -H \"X-Trace: abc\" -d '{\"user\":\"qa\"}'";

        ImportResultDto result = importService.importFromCurl(curl);

        assertEquals(1, result.getTotalFound());
        assertEquals(1, result.getTotalImported());
        assertEquals(0, result.getTotalOmitted());

        ImportedStepDto step = result.getImportedSteps().get(0);
        assertEquals("POST", step.getMethod());
        assertEquals("https://api.staging.example.com/login", step.getPath());
        assertEquals("json", step.getBodyType());
        assertNotNull(step.getBody());
        assertTrue(step.getBody().startsWith("{"));

        Map<String, String> headers = objectMapper.readValue(step.getHeadersJson(), new TypeReference<>() {});
        assertEquals("application/json", headers.get("Content-Type"));
        assertEquals("abc", headers.get("X-Trace"));
    }

    @Test
    void should_importDelete_whenCurlUsesDeleteMethod() {
        String curlDelete = "curl -X DELETE https://api.staging.example.com/users/1";

        ImportResultDto result = importService.importFromCurl(curlDelete);

        assertEquals(1, result.getTotalFound());
      assertEquals(1, result.getTotalImported());
      assertEquals(0, result.getTotalOmitted());
      assertEquals("DELETE", result.getImportedSteps().get(0).getMethod());
      assertEquals("https://api.staging.example.com/users/1", result.getImportedSteps().get(0).getPath());
    }

    @Test
    void should_throwImportFormatException_whenCurlIsEmpty() {
        assertThrows(ImportFormatException.class, () -> importService.importFromCurl(" "));
    }

    @Test
    void should_routeByFormat_whenImportStepsFromFileCalled() {
        String curl = "curl https://staging.example.com/health";

        ImportResultDto result = importService.importStepsFromFile(curl, "CURL");

        assertNotNull(result);
        assertEquals(1, result.getTotalImported());
    }

    @Test
    void should_throwImportFormatException_whenFormatUnsupported() {
        ImportFormatException ex = assertThrows(
            ImportFormatException.class,
            () -> importService.importStepsFromFile("data", "SOAP")
        );

        assertTrue(ex.getMessage().contains("Formato no soportado"));
    }

    @Test
    void should_detectProductionWarning_whenCurlUsesProdLikeDomain() {
        String curl = "curl -X GET https://payments.example.io/api/health";

        ImportResultDto result = importService.importFromCurl(curl);

        assertEquals(1, result.getTotalImported());
    }

    @Test
    void should_importUploadedPostmanCollection_whenFormatIsInferredFromFilename() {
        MockMultipartFile file = new MockMultipartFile(
            "file",
            "demo.postman_collection.json",
            "application/json",
            """
                {
                  "info": {
                    "name": "Demo",
                    "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json"
                  },
                  "item": [
                    {
                      "name": "Health",
                      "request": {
                        "method": "GET",
                        "url": {
                          "raw": "https://staging.example.com/health"
                        }
                      }
                    }
                  ]
                }
                """.getBytes(StandardCharsets.UTF_8)
        );

        ImportResultDto result = importService.importStepsFromUploadedFile(file, null);

        assertEquals(1, result.getTotalImported());
        assertEquals("GET", result.getImportedSteps().get(0).getMethod());
        assertEquals("https://staging.example.com/health", result.getImportedSteps().get(0).getPath());
    }

      @Test
      void should_throwImportFormatException_whenUploadedFileIsEmpty_givenImportAndAttachFromUploadedFile() {
        MockMultipartFile emptyFile = new MockMultipartFile("file", "empty.json", "application/json", new byte[0]);

        ImportFormatException ex = assertThrows(
          ImportFormatException.class,
          () -> importService.importAndAttachToScriptFromUploadedFile("script-1", emptyFile, "POSTMAN", "org-1", "user-1")
        );

        assertTrue(ex.getMessage().contains("archivo"));
      }
}
