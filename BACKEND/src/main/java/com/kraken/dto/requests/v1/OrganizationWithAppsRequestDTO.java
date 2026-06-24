package com.kraken.dto.requests.v1;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.List;

@Data
public class OrganizationWithAppsRequestDTO {
    @NotNull
    @Valid
    private OrganizationRequestDTO organization;
    @NotNull
    private List<ApplicationRequestDTO> applications;

    @Data
    public static class ApplicationRequestDTO {
        @NotNull
        private String name;
        private Boolean active = true;
    }
}
