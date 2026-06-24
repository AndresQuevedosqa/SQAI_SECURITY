package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class UpdateConnectionStatusRequestDTO {

    @NotBlank(message = "status is required")
    @Pattern(regexp = "enabled|disabled", message = "Status must be 'enabled' or 'disabled'")
    private String status;
}
