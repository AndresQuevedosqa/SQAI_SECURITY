package com.sqai.strategies.dto;

import lombok.Data;
import java.util.Date;

@Data
public class StrategyCommentResponse {
    private Long id;
    private Long strategyId;
    private String author;
    private String content;
    private Date createdAt;
}
