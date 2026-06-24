package com.kraken.dto.requests.v1;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateIntegrationConnectionRequestDTO {

    @NotBlank(message = "Provider is required")
    @Pattern(regexp = "jira|azure_devops", message = "Provider must be 'jira' or 'azure_devops'")
    private String provider;

    @NotBlank(message = "Base URL is required")
    @Pattern(regexp = "https://.*", message = "Base URL must start with https://")
    @Size(max = 500, message = "Base URL must be <= 500 chars")
    @JsonProperty("base_url")
    private String baseUrl;

    @NotBlank(message = "Project is required")
    @Size(max = 255, message = "Project must be <= 255 chars")
    private String project;

    @Size(max = 50, message = "Project key must be <= 50 chars")
    @JsonProperty("project_key")
    private String projectKey;

    @NotBlank(message = "Environment is required")
    @Pattern(regexp = "dev|qa|prod", message = "Environment must be 'dev', 'qa' or 'prod'")
    private String environment;

    @Email(message = "Email must be valid")
    @Size(max = 255, message = "Email must be <= 255 chars")
    private String email;

    @NotBlank(message = "Credential type is required")
    @Pattern(regexp = "api_token|pat", message = "Credential type must be 'api_token' or 'pat'")
    @JsonProperty("credential_type")
    private String credentialType;

    @NotBlank(message = "Secret is required")
    @Size(max = 1000, message = "Secret must be <= 1000 chars")
    private String secret;
}
