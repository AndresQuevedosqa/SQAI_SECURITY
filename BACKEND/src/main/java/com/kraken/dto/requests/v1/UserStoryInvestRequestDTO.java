package com.kraken.dto.requests.v1;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class UserStoryInvestRequestDTO {
    @NotBlank(message = "El campo 'user_input' es obligatorio.")
    private String userInput;
}
