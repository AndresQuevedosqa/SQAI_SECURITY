package com.sqai.strategies.dto;

import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

@Data
public class StrategyGenerationRequest {
    private String inputText;
    private MultipartFile inputFile;
    private String systemType;
    private String stack;
    private String[] nfrs;
    private String[] constraints;
    private String output;
}
