package com.performance.scriptsPerformance.dto;

import com.performance.scriptsPerformance.entity.PerformanceSavedScript;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SavedScriptDto {
    private String id;
    private String scriptId;
    private Boolean finalized;
    private String variablesJson;
    private String notes;
    private LocalDateTime createdAt;
    private String createdBy;

    public static SavedScriptDto fromEntity(PerformanceSavedScript entity) {
        return SavedScriptDto.builder()
            .id(entity.getId())
            .scriptId(entity.getScriptId())
            .finalized(entity.getIsFinalized())
            .variablesJson(entity.getVariablesJson())
            .notes(entity.getNotes())
            .createdAt(entity.getCreatedAt())
            .createdBy(entity.getCreatedBy())
            .build();
    }
}
