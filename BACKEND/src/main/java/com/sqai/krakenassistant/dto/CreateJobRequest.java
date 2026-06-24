package com.sqai.krakenassistant.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class CreateJobRequest {

    @NotNull(message = "El campo input_type es obligatorio")
    @JsonProperty("input_type")
    private InputType inputType;

    @NotBlank(message = "El campo input_text no puede estar vacío")
    @Size(max = 4000, message = "El campo input_text no puede exceder 4000 caracteres")
    @JsonProperty("input_text")
    private String inputText;

    // UUID v4 opcional — si presente debe existir en la org del usuario
    @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-4[0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12}$",
             message = "El campo test_case_id debe ser un UUID v4 válido")
    @JsonProperty("test_case_id")
    private String testCaseId;

    @NotNull(message = "El campo source es obligatorio")
    @JsonProperty("source")
    private JobSource source;

    public InputType getInputType() { return inputType; }
    public void setInputType(InputType inputType) { this.inputType = inputType; }

    public String getInputText() { return inputText; }
    public void setInputText(String inputText) { this.inputText = inputText; }

    public String getTestCaseId() { return testCaseId; }
    public void setTestCaseId(String testCaseId) { this.testCaseId = testCaseId; }

    public JobSource getSource() { return source; }
    public void setSource(JobSource source) { this.source = source; }
}