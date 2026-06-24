package com.sqai.strategies.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class StrategyCommentRequest {
    @NotBlank
    @Size(max = 2000)
    private String content;
}
