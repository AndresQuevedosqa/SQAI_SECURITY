package com.kraken.dto.requests.v1;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.AccessLevel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@Data
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ExportTestCasesRequestDTO {
    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExportCasePayloadDTO {
        private String id;
        private String name;
        private String description;
    }

    @NotBlank(message = "Connection ID is required")
    @Size(min = 36, max = 36, message = "Connection ID must be 36 chars")
    @JsonProperty("connection_id")
    private String connectionId;

    @NotBlank(message = "Sprint or folder is required")
    @Size(min = 1, max = 255, message = "Sprint/folder must be between 1 and 255 chars")
    @JsonProperty("sprint_or_folder")
    private String sprintOrFolder;

    @Valid
    @JsonProperty("cases")
    private List<ExportCasePayloadDTO> cases;

    @Valid
    @Setter(AccessLevel.NONE)
    private List<ExportCasePayloadDTO> testCaseIds;

    @JsonIgnore
    private boolean fromTestCaseIds;

    @JsonAnySetter
    private void handleUnknownProperty(String key, Object value) {
        // Ignore unknown properties during deserialization
    }

    // Setter para compatibilidad con tests que usan List<Long> (convert to String)
    // Legacy setTestCaseIds(List<Long>) removed: use List<String> only.

    // Setter para deserialización JSON: convierte Object a List<ExportCasePayloadDTO> (String-based)
    @JsonSetter("test_case_ids")
    public void setTestCaseIdsFromJson(Object value) {
        if (value == null) {
            this.testCaseIds = Collections.emptyList();
            return;
        }

        if (value instanceof List<?> list) {
            List<ExportCasePayloadDTO> result = new ArrayList<>();
            for (Object item : list) {
                if (item instanceof ExportCasePayloadDTO dto) {
                    result.add(dto);
                } else if (item instanceof String id) {
                    result.add(new ExportCasePayloadDTO(id, "Case " + id, "Case " + id));
                } else if (item instanceof java.util.Map<?, ?> map) {
                    String id = extractString(map.get("id"));
                    if (id == null) {
                        id = extractString(map.get("test_automation_id"));
                    }
                    String name = extractString(map.get("name"));
                    String desc = extractString(map.get("description"));
                    if (id != null) {
                        result.add(new ExportCasePayloadDTO(id, name, desc));
                    }
                }
            }
            this.testCaseIds = result;
            this.fromTestCaseIds = true;
        }
    }

    // Compatibilidad: extrae String seguro de un Object
    private String extractString(Object obj) {
        if (obj == null) return null;
        if (obj instanceof String s) return s;
        return obj.toString();
    }

    /**
     * Retorna los casos a exportar, unificando los campos 'cases' y 'test_case_ids'.
     * Si 'cases' está vacío/nulo, usa 'test_case_ids' como fuente.
     */
    public List<ExportCasePayloadDTO> getCases() {
        if (cases != null && !cases.isEmpty()) {
            return cases;
        }
        if (testCaseIds != null && !testCaseIds.isEmpty()) {
            return testCaseIds;
        }
        return Collections.emptyList();
    }
}